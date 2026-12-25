package io.github.manakit.webview

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Abstraction for Mana's `WebViewPage` global.
 * Android apps can supply a real `android.webkit.WebView`-backed implementation
 * to handle Cloudflare or JS-rendered pages.
 */
interface ManaWebViewProvider {
    suspend fun create(): ManaWebViewPage
}

interface ManaWebViewPage {
    suspend fun goto(url: String)
    suspend fun evaluateScript(script: String): String
    suspend fun close()
}

/**
 * Lightweight HTTP-backed fallback matching `WebViewPageShim` in Mana's test harness.
 * Supports `goto(url)` and `evaluateScript("document.documentElement.outerHTML")`.
 */
class HttpFallbackWebViewProvider(
    private val httpClient: OkHttpClient = OkHttpClient(),
) : ManaWebViewProvider {
    private val active = AtomicBoolean(false)

    override suspend fun create(): ManaWebViewPage {
        check(active.compareAndSet(false, true)) {
            "A WebView is already active for this source"
        }
        return HttpFallbackWebViewPage(httpClient) { active.set(false) }
    }
}

private class HttpFallbackWebViewPage(
    private val httpClient: OkHttpClient,
    private val onClose: () -> Unit,
) : ManaWebViewPage {
    private var html: String = ""
    private var closed: Boolean = false

    override suspend fun goto(url: String) {
        check(!closed) { "WebView page is closed" }
        html = withContext(Dispatchers.IO) {
            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} loading $url")
                }
                response.body?.bytes()?.toString(Charsets.UTF_8) ?: ""
            }
        }
    }

    override suspend fun evaluateScript(script: String): String {
        check(!closed) { "WebView page is closed" }
        if (!script.contains("document.documentElement.outerHTML")) {
            throw UnsupportedOperationException("Fallback WebView cannot evaluate: $script")
        }
        return html
    }

    override suspend fun close() {
        if (closed) return
        closed = true
        onClose()
    }
}
