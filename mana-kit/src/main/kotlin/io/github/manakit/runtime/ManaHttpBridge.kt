package io.github.manakit.runtime

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Implements Mana's `__manaHTTPBridge` host adapter backed by [OkHttpClient].
 */
class ManaHttpBridge(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val bodies = ConcurrentHashMap<String, ByteArray>()
    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val nextBodyId = AtomicLong(0)

    suspend fun handleMessage(messageJson: String): String {
        val msg = json.parseToJsonElement(messageJson).jsonObject
        val operation = msg["operation"]?.jsonPrimitive?.intOrNull ?: -1
        val result = when (operation) {
            OP_FETCH -> fetchNative(msg)
            OP_READ -> readBody(msg)
            OP_RELEASE -> {
                msg["bodyID"]?.jsonPrimitive?.content?.let { bodies.remove(it) }
                buildJsonObject {}
            }
            OP_CANCEL -> {
                msg["requestID"]?.jsonPrimitive?.content?.let { activeCalls.remove(it)?.cancel() }
                buildJsonObject {}
            }
            OP_CREATE_BODY -> {
                val base64Value = msg["value"]?.jsonPrimitive?.content ?: ""
                val bytes = decodeBase64(base64Value)
                storeBody(bytes)
            }
            else -> buildJsonObject {}
        }
        return json.encodeToString(JsonObject.serializer(), result)
    }

    private suspend fun fetchNative(msg: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        val url = msg["url"]?.jsonPrimitive?.content
            ?: error("Fetch message missing url")
        val methodIndex = msg["method"]?.jsonPrimitive?.intOrNull ?: 0
        val method = METHODS.getOrElse(methodIndex) { "GET" }
        val timeoutMs = msg["timeoutMs"]?.jsonPrimitive?.longOrNull ?: 30_000L
        val requestId = msg["requestID"]?.jsonPrimitive?.content

        val headersBuilder = Headers.Builder()
        var contentTypeHeader: String? = null
        msg["headers"]?.jsonObject?.forEach { (k, v) ->
            val value = v.jsonPrimitive.content
            headersBuilder.add(k, value)
            if (k.equals("content-type", ignoreCase = true)) {
                contentTypeHeader = value
            }
        }

        val bodyElement = msg["body"]
        val bodyKind = msg["bodyKind"]?.jsonPrimitive?.intOrNull
        val requestBody = if (bodyElement != null && method !in NO_BODY_METHODS) {
            val rawString = bodyElement.jsonPrimitive.content
            val mediaType = contentTypeHeader?.toMediaTypeOrNull()
            if (bodyKind == BODY_BYTES) {
                decodeBase64(rawString).toRequestBody(mediaType)
            } else {
                rawString.toRequestBody(mediaType)
            }
        } else if (method in REQUIRES_EMPTY_BODY_METHODS) {
            ByteArray(0).toRequestBody(null)
        } else {
            null
        }

        val request = Request.Builder()
            .url(url)
            .headers(headersBuilder.build())
            .method(method, requestBody)
            .build()

        val client = if (timeoutMs != 30_000L) {
            httpClient.newBuilder()
                .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .build()
        } else {
            httpClient
        }

        val call = client.newCall(request)
        if (requestId != null) {
            activeCalls[requestId] = call
        }

        try {
            call.execute().use { response ->
                val bytes = response.body?.bytes() ?: ByteArray(0)
                val stored = storeBody(bytes)
                val responseHeaders = buildJsonObject {
                    for (name in response.headers.names()) {
                        put(name.lowercase(), response.headers.values(name).joinToString(", "))
                    }
                }
                buildJsonObject {
                    put("bodyID", stored["bodyID"]!!)
                    put("sessionID", stored["sessionID"]!!)
                    put("status", response.code)
                    put("url", response.request.url.toString())
                    put("headers", responseHeaders)
                }
            }
        } finally {
            if (requestId != null) {
                activeCalls.remove(requestId)
            }
        }
    }

    private fun readBody(msg: JsonObject): JsonObject {
        val bodyId = msg["bodyID"]?.jsonPrimitive?.content
            ?: error("Read message missing bodyID")
        val bytes = bodies[bodyId]
            ?: error("Response body $bodyId was released")
        val reader = msg["reader"]?.jsonPrimitive?.intOrNull ?: 0
        val value = if (reader == READER_BASE64) {
            encodeBase64(bytes)
        } else {
            decodeStrictUtf8(bytes)
        }
        return buildJsonObject { put("value", value) }
    }

    private fun storeBody(bytes: ByteArray): JsonObject {
        val bodyId = nextBodyId.incrementAndGet().toString()
        bodies[bodyId] = bytes
        return buildJsonObject {
            put("bodyID", bodyId)
            put("sessionID", "mana-kit")
        }
    }

    fun clear() {
        bodies.clear()
        activeCalls.values.forEach { it.cancel() }
        activeCalls.clear()
    }

    private fun decodeStrictUtf8(bytes: ByteArray): String {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            error("String could not be serialized with encoding: Unicode (UTF-8)")
        }
    }

    private fun decodeBase64(value: String): ByteArray =
        try {
            Base64.decode(value, Base64.DEFAULT)
        } catch (_: Throwable) {
            java.util.Base64.getDecoder().decode(value)
        }

    private fun encodeBase64(bytes: ByteArray): String =
        try {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            java.util.Base64.getEncoder().encodeToString(bytes)
        }

    companion object {
        private val METHODS = listOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        private val NO_BODY_METHODS = setOf("GET", "HEAD")
        private val REQUIRES_EMPTY_BODY_METHODS = setOf("POST", "PUT", "PATCH")

        private const val OP_FETCH = 0
        private const val OP_READ = 1
        private const val OP_RELEASE = 2
        private const val OP_CANCEL = 3
        private const val OP_CREATE_BODY = 4

        private const val BODY_BYTES = 3
        private const val READER_BASE64 = 1
    }
}
