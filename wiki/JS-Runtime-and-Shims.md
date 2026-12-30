# JS Runtime & Shims

`ManaQuickJsRuntime` injects a lightweight bootstrap (`BOOTSTRAP_JS` and `INIT_TARGET_JS`) into QuickJS before evaluating the `.mana` bundle:

- **Globals:** `globalThis.global`, `globalThis.self`, `console.{log,info,warn,error,debug}`, `moment` (`mana-kit/moment.min.js`), `Buffer` (`from`, `alloc`, `isBuffer`, `concat`)
- **Timers:** `setTimeout`, `clearTimeout`, `setInterval`, `clearInterval` backed by `__manaTimerNative.wait(id, ms)` and `__manaTimerNative.cancel(id)`
- **Storage:** `ObjectStore` and `SecureStore` wrapping `__manaObjectStoreNative` and `__manaSecureStoreNative`
- **HTTP:** `__manaHTTPBridge.{now, send}` wrapping `__manaHttpNative.sendJson`
- **WebView:** `WebViewPage.create()` wrapping `__manaWebViewNative.{create, goto, evaluateScript, close}`
- **Target Dispatch:** `__manaCall(method, argsJson)` (including `ChapterData.document` `HttpResponse` serialization) and `__manaFetchImage(origin, url)` (invoking `Symbol.for("mana.http.image.v1")`)
