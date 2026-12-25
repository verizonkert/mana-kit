# 02. Architecture

Mana-Kit is structured into four layers:

```
+--------------------------------------------------------------+
|  App / Reader / Tracker UI (Kotlin Coroutines)               |
+--------------------------------------------------------------+
|  ManaKit & ManaExtension (Typed Kotlin API)                  |
|  - getSectionsForPage, search, getContent, getChapters, ...  |
+--------------------------------------------------------------+
|  ManaQuickJsRuntime (QuickJS Engine + JS Bootstrap)          |
|  - Top-level await, cancellable timers, JSON marshaling      |
+--------------------------------------------------------------+
|  Host Bridges                                                |
|  - ManaHttpBridge (OkHttpClient)                             |
|  - ManaKeyValueStore (InMemory / SharedPreferences)          |
|  - ManaWebViewProvider (Android WebView / HTTP fallback)     |
+--------------------------------------------------------------+
```

## Execution Flow

1. `ManaRepositoryClient` fetches `<repoUrl>/sources.json` and downloads `<repoUrl>/sources/<path>.mana`.
2. `ManaQuickJsRuntime.create(...)` creates a `QuickJs` instance, binds host globals (`__manaHttpNative`, `__manaObjectStoreNative`, `__manaSecureStoreNative`, `__manaWebViewNative`, `__manaTimerNative`, `console`), evaluates `BOOTSTRAP_JS`, evaluates the `.mana` bundle, and instantiates `new globalThis.Target()`.
3. `ManaExtension` wraps `ManaQuickJsRuntime` and serializes/deserializes arguments and return values with `kotlinx.serialization.json`.
