# Custom OkHttp & WebView Example

```kotlin
val customClient = OkHttpClient.Builder()
    .addInterceptor { chain ->
        val req = chain.request().newBuilder()
            .header("User-Agent", "MyMangaApp/1.0")
            .build()
        chain.proceed(req)
    }
    .build()

val customWebViewProvider = object : ManaWebViewProvider {
    override suspend fun create(): ManaWebViewPage {
        // Return an Android WebView-backed ManaWebViewPage implementation
        TODO("Hook android.webkit.WebView here")
    }
}

val manaKit = ManaKit(
    httpClient = customClient,
    webViewProvider = customWebViewProvider,
    logger = { level, msg -> android.util.Log.d("ManaKit-$level", msg) },
)
```
