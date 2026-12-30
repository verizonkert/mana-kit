package io.github.manakit.runtime

import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.define
import com.dokar.quickjs.binding.function
import io.github.manakit.store.ManaKeyValueStore
import io.github.manakit.webview.ManaWebViewPage
import io.github.manakit.webview.ManaWebViewProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import java.io.Closeable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Executes a single `.mana` JS bundle inside an isolated QuickJS engine with
 * all Mana host globals (`__manaHTTPBridge`, `ObjectStore`, `SecureStore`, `WebViewPage`).
 */
class ManaQuickJsRuntime internal constructor(
    private val quickJs: QuickJs,
    private val httpBridge: ManaHttpBridge,
    private val objectStore: ManaKeyValueStore,
    private val secureStore: ManaKeyValueStore,
    private val webViewProvider: ManaWebViewProvider,
    private val json: Json,
) : Closeable {

    private val mutex = Mutex()
    private val webViewPages = ConcurrentHashMap<Int, ManaWebViewPage>()
    private val nextWebViewId = AtomicInteger(0)
    private val timerJobs = ConcurrentHashMap<Int, Job>()
    private var closed = false

    suspend fun callMethodJson(method: String, argsJson: String = "[]"): String = mutex.withLock {
        check(!closed) { "ManaQuickJsRuntime is closed" }
        val escapedMethod = json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(method))
        val escapedArgs = json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(argsJson))
        quickJs.evaluate<String>("await globalThis.__manaCall($escapedMethod, $escapedArgs)")
    }

    suspend fun getPropertyJson(property: String): String = mutex.withLock {
        check(!closed) { "ManaQuickJsRuntime is closed" }
        val escapedProp = json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(property))
        quickJs.evaluate<String>("globalThis.__manaProp($escapedProp)")
    }

    suspend fun hasMethod(method: String): Boolean = mutex.withLock {
        check(!closed) { "ManaQuickJsRuntime is closed" }
        val escapedMethod = json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(method))
        quickJs.evaluate<Boolean>("globalThis.__manaHas($escapedMethod)")
    }

    suspend fun fetchImageJson(origin: Int, url: String): String = mutex.withLock {
        check(!closed) { "ManaQuickJsRuntime is closed" }
        val escapedUrl = json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(url))
        quickJs.evaluate<String>("await globalThis.__manaFetchImage($origin, $escapedUrl)")
    }

    suspend fun triggerPreferenceChange(fieldId: String, valueJson: String): Unit = mutex.withLock {
        check(!closed) { "ManaQuickJsRuntime is closed" }
        val escapedId = json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(fieldId))
        val escapedVal = json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(valueJson))
        quickJs.evaluate<Any?>("await globalThis.__manaFormChange($escapedId, $escapedVal)")
    }

    suspend fun triggerPreferenceAction(buttonId: String): Unit = mutex.withLock {
        check(!closed) { "ManaQuickJsRuntime is closed" }
        val escapedId = json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(buttonId))
        quickJs.evaluate<Any?>("await globalThis.__manaFormAction($escapedId)")
    }

    override fun close() {
        if (closed) return
        closed = true
        timerJobs.values.forEach { it.cancel() }
        timerJobs.clear()
        httpBridge.clear()
        webViewPages.clear()
        quickJs.close()
    }

    companion object {
        suspend fun create(
            bundleJs: String,
            httpBridge: ManaHttpBridge,
            objectStore: ManaKeyValueStore,
            secureStore: ManaKeyValueStore,
            webViewProvider: ManaWebViewProvider,
            json: Json = Json { ignoreUnknownKeys = true },
            logger: (String, String) -> Unit = { _, _ -> },
        ): ManaQuickJsRuntime {
            val qjs = QuickJs.create(Dispatchers.Default)
            val runtime = ManaQuickJsRuntime(
                quickJs = qjs,
                httpBridge = httpBridge,
                objectStore = objectStore,
                secureStore = secureStore,
                webViewProvider = webViewProvider,
                json = json,
            )

            try {
                runtime.bindHostGlobals(logger)
                qjs.evaluate<Any?>(BOOTSTRAP_JS)
                loadMomentJs()?.let { qjs.evaluate<Any?>(it) }
                qjs.evaluate<Any?>(bundleJs)
                qjs.evaluate<Any?>(INIT_TARGET_JS)
            } catch (t: Throwable) {
                runtime.close()
                throw t
            }
            return runtime
        }

        private fun loadMomentJs(): String? =
            ManaQuickJsRuntime::class.java.classLoader
                ?.getResourceAsStream("mana-kit/moment.min.js")
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
    }

    private fun bindHostGlobals(logger: (String, String) -> Unit) {
        quickJs.define("console") {
            function("log") { args -> logger("LOG", args.joinToString(" ")) }
            function("info") { args -> logger("INFO", args.joinToString(" ")) }
            function("warn") { args -> logger("WARN", args.joinToString(" ")) }
            function("error") { args -> logger("ERROR", args.joinToString(" ")) }
            function("debug") { args -> logger("DEBUG", args.joinToString(" ")) }
        }

        quickJs.define("__manaHttpNative") {
            asyncFunction("sendJson") { args ->
                val payload = args.firstOrNull() as? String ?: "{}"
                httpBridge.handleMessage(payload)
            }
        }

        quickJs.define("__manaTimerNative") {
            asyncFunction("wait") { args ->
                val id = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                val ms = (args.getOrNull(1) as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
                try {
                    coroutineScope {
                        val job = launch { delay(ms) }
                        timerJobs[id] = job
                        job.join()
                    }
                } catch (_: CancellationException) {
                    // Cancelled via clearTimeout / clearInterval
                } finally {
                    timerJobs.remove(id)
                }
                Unit
            }
            function("cancel") { args ->
                val id = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                timerJobs.remove(id)?.cancel()
                Unit
            }
        }

        bindStore("__manaObjectStoreNative", objectStore)
        bindStore("__manaSecureStoreNative", secureStore)

        quickJs.define("__manaWebViewNative") {
            asyncFunction("create") { _ ->
                val page = webViewProvider.create()
                val id = nextWebViewId.incrementAndGet()
                webViewPages[id] = page
                id
            }
            asyncFunction("goto") { args ->
                val id = (args[0] as Number).toInt()
                val url = args[1] as String
                val page = webViewPages[id] ?: error("WebView page $id not found")
                page.goto(url)
            }
            asyncFunction("evaluateScript") { args ->
                val id = (args[0] as Number).toInt()
                val script = args[1] as String
                val page = webViewPages[id] ?: error("WebView page $id not found")
                page.evaluateScript(script)
            }
            asyncFunction("close") { args ->
                val id = (args[0] as Number).toInt()
                webViewPages.remove(id)?.close()
            }
        }
    }

    private fun bindStore(name: String, store: ManaKeyValueStore) {
        quickJs.define(name) {
            asyncFunction("call") { args ->
                val op = args[0] as String
                val key = args[1] as String
                val valueJson = args.getOrNull(2) as? String
                when (op) {
                    "get" -> encodeElement(store.get(key))
                    "set" -> {
                        val element = if (valueJson == null || valueJson == "undefined") {
                            null
                        } else {
                            json.parseToJsonElement(valueJson)
                        }
                        store.set(key, element)
                        "null"
                    }
                    "remove" -> {
                        store.remove(key)
                        "null"
                    }
                    "string" -> encodeElement(store.string(key)?.let { JsonPrimitive(it) })
                    "boolean" -> encodeElement(store.boolean(key)?.let { JsonPrimitive(it) })
                    "number" -> encodeElement(store.number(key)?.let { JsonPrimitive(it) })
                    "stringArray" -> encodeElement(
                        store.stringArray(key)?.let { list ->
                            JsonArray(list.map { JsonPrimitive(it) })
                        }
                    )
                    else -> error("Unknown store op: $op")
                }
            }
        }
    }

    private fun encodeElement(element: JsonElement?): String =
        if (element == null || element is JsonNull) {
            "null"
        } else {
            json.encodeToString(JsonElement.serializer(), element)
        }
}

private const val BOOTSTRAP_JS = """
(function() {
  globalThis.global = globalThis;
  globalThis.self = globalThis;

  if (typeof globalThis.Buffer === "undefined") {
    globalThis.Buffer = {
      from: function(data) {
        if (typeof data === "string") {
          var arr = [];
          for (var i = 0; i < data.length; i++) arr.push(data.charCodeAt(i) & 0xff);
          return new Uint8Array(arr);
        }
        return new Uint8Array(data);
      },
      alloc: function(size) { return new Uint8Array(size); },
      isBuffer: function(obj) { return obj instanceof Uint8Array; },
      concat: function(buffers) {
        var total = 0;
        for (var i = 0; i < buffers.length; i++) total += buffers[i].length;
        var result = new Uint8Array(total);
        var offset = 0;
        for (var j = 0; j < buffers.length; j++) {
          result.set(buffers[j], offset);
          offset += buffers[j].length;
        }
        return result;
      }
    };
  }

  var timerId = 0;
  var activeTimers = new Set();

  globalThis.setTimeout = function(fn, ms) {
    var id = ++timerId;
    var args = Array.prototype.slice.call(arguments, 2);
    activeTimers.add(id);
    __manaTimerNative.wait(id, Number(ms) || 0).then(function() {
      if (activeTimers.delete(id) && typeof fn === "function") {
        fn.apply(undefined, args);
      }
    });
    return id;
  };

  globalThis.clearTimeout = function(id) {
    if (activeTimers.delete(id)) {
      __manaTimerNative.cancel(id);
    }
  };

  globalThis.setInterval = function(fn, ms) {
    var id = ++timerId;
    var args = Array.prototype.slice.call(arguments, 2);
    var delayMs = Math.max(10, Number(ms) || 10);
    activeTimers.add(id);
    function tick() {
      __manaTimerNative.wait(id, delayMs).then(function() {
        if (!activeTimers.has(id)) return;
        if (typeof fn === "function") fn.apply(undefined, args);
        if (activeTimers.has(id)) tick();
      });
    }
    tick();
    return id;
  };

  globalThis.clearInterval = function(id) {
    if (activeTimers.delete(id)) {
      __manaTimerNative.cancel(id);
    }
  };

  function makeStore(nativeBridge) {
    return {
      get: function(k) {
        return nativeBridge.call("get", String(k)).then(function(r) { return JSON.parse(r); });
      },
      set: function(k, v) {
        var encoded = v === undefined ? "null" : JSON.stringify(v);
        return nativeBridge.call("set", String(k), encoded).then(function() {});
      },
      remove: function(k) {
        return nativeBridge.call("remove", String(k)).then(function() {});
      },
      string: function(k) {
        return nativeBridge.call("string", String(k)).then(function(r) { return JSON.parse(r); });
      },
      boolean: function(k) {
        return nativeBridge.call("boolean", String(k)).then(function(r) { return JSON.parse(r); });
      },
      number: function(k) {
        return nativeBridge.call("number", String(k)).then(function(r) { return JSON.parse(r); });
      },
      stringArray: function(k) {
        return nativeBridge.call("stringArray", String(k)).then(function(r) { return JSON.parse(r); });
      }
    };
  }

  globalThis.ObjectStore = makeStore(__manaObjectStoreNative);
  globalThis.SecureStore = makeStore(__manaSecureStoreNative);

  globalThis.__manaHTTPBridge = {
    now: function() { return Date.now(); },
    send: function(msg) {
      return __manaHttpNative.sendJson(JSON.stringify(msg)).then(function(r) { return JSON.parse(r); });
    }
  };

  globalThis.WebViewPage = {
    create: function() {
      return __manaWebViewNative.create().then(function(id) {
        return {
          goto: function(url) { return __manaWebViewNative.goto(id, String(url)); },
          evaluateScript: function(script) { return __manaWebViewNative.evaluateScript(id, String(script)); },
          close: function() { return __manaWebViewNative.close(id); }
        };
      });
    }
  };
})();
"""

private const val INIT_TARGET_JS = """
(function() {
  if (typeof globalThis.Target !== "function") {
    throw new Error("No Target class exported by .mana bundle");
  }
  var target = new globalThis.Target();
  globalThis.__manaTarget = target;
  if (typeof target.onEnvironmentLoaded === "function") {
    Promise.resolve(target.onEnvironmentLoaded()).catch(function() {});
  }

  globalThis.__manaHas = function(method) {
    return typeof target[method] === "function";
  };

  globalThis.__manaProp = function(prop) {
    var val = target[prop];
    return JSON.stringify(val === undefined ? null : val);
  };

  globalThis.__manaCall = function(method, argsJson) {
    if (typeof target[method] !== "function") {
      throw new Error("Target does not implement " + method);
    }
    var args = JSON.parse(argsJson || "[]");
    return Promise.resolve(target[method].apply(target, args)).then(function(res) {
      if (res && typeof res === "object" && res.document && typeof res.document.base64 === "function") {
        var doc = res.document;
        return Promise.resolve(doc.base64()).then(function(b64) {
          var ct = doc.headers && typeof doc.headers.get === "function"
            ? (doc.headers.get("content-type") || "")
            : "";
          var out = {
            pages: res.pages || [],
            document: {
              status: doc.status || 200,
              url: doc.url || null,
              contentType: ct,
              base64: b64
            }
          };
          if (typeof doc.releaseNative === "function") doc.releaseNative();
          return JSON.stringify(out);
        });
      }
      return JSON.stringify(res === undefined ? null : res);
    });
  };

  var IMAGE_DISPATCH = Symbol.for("mana.http.image.v1");
  globalThis.__manaFetchImage = function(origin, url) {
    var req = { url: url, origin: origin };
    var client = origin === 1
      ? (typeof target.getCoverTransport === "function" ? target.getCoverTransport(req) : null)
      : (typeof target.getPageTransport === "function" ? target.getPageTransport(req) : null);
    if (!client || typeof client[IMAGE_DISPATCH] !== "function") {
      return Promise.resolve(JSON.stringify({ useDirectHttp: true }));
    }
    return Promise.resolve(client[IMAGE_DISPATCH](req)).then(function(resp) {
      return Promise.resolve(resp.base64()).then(function(b64) {
        var ct = resp.headers && typeof resp.headers.get === "function"
          ? (resp.headers.get("content-type") || "")
          : "";
        var status = resp.status || 0;
        if (typeof resp.releaseNative === "function") resp.releaseNative();
        return JSON.stringify({ useDirectHttp: false, status: status, contentType: ct, base64: b64 });
      });
    });
  };

  function findFormElement(form, id) {
    if (!form || !Array.isArray(form.sections)) return null;
    for (var i = 0; i < form.sections.length; i++) {
      var s = form.sections[i];
      var children = s.children || [];
      for (var j = 0; j < children.length; j++) {
        if (children[j] && children[j].id === id) return children[j];
      }
      if (s.field && s.field.id === id) return s.field;
    }
    return null;
  }

  globalThis.__manaFormChange = function(fieldId, valueJson) {
    if (typeof target.getPreferenceMenu !== "function") return Promise.resolve();
    var val = JSON.parse(valueJson);
    return Promise.resolve(target.getPreferenceMenu()).then(function(form) {
      var el = findFormElement(form, fieldId);
      if (el && typeof el.didChange === "function") {
        return el.didChange(val);
      }
    });
  };

  globalThis.__manaFormAction = function(buttonId) {
    if (typeof target.getPreferenceMenu !== "function") return Promise.resolve();
    return Promise.resolve(target.getPreferenceMenu()).then(function(form) {
      var el = findFormElement(form, buttonId);
      if (el && typeof el.action === "function") {
        return el.action();
      }
    });
  };
})();
"""
