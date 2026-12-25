# ManaQuickJsRuntime

`io.github.manakit.runtime.ManaQuickJsRuntime` manages an isolated `QuickJs` instance for one `.mana` bundle.

## Creation

```kotlin
ManaQuickJsRuntime.create(
    bundleJs = bundleJs,
    httpBridge = httpBridge,
    objectStore = objectStore,
    secureStore = secureStore,
    webViewProvider = webViewProvider,
    json = json,
    logger = logger,
)
```

## Methods

- `suspend fun callMethodJson(method: String, argsJson: String = "[]"): String`
- `suspend fun getPropertyJson(property: String): String`
- `suspend fun hasMethod(method: String): Boolean`
- `suspend fun fetchImageJson(origin: Int, url: String): String`
- `suspend fun triggerPreferenceChange(fieldId: String, valueJson: String)`
- `suspend fun triggerPreferenceAction(buttonId: String)`
- `override fun close()`
