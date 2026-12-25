# API Reference

Overview of the public Kotlin API in `io.github.manakit`:

| Class / Interface | Package | Description |
| --- | --- | --- |
| [`ManaKit`](ManaKit) | `io.github.manakit` | Main entry point for fetching repositories and loading extensions |
| [`ManaRepositoryClient`](ManaRepositoryClient) | `io.github.manakit.repo` | Fetches `sources.json` and downloads `.mana` bundles |
| [`ManaExtension`](ManaExtension) | `io.github.manakit.extension` | Typed Kotlin wrapper for sources and trackers |
| [`ManaQuickJsRuntime`](ManaQuickJsRuntime) | `io.github.manakit.runtime` | QuickJS engine host with async JS/Kotlin bridges |
| [`ManaHttpBridge`](Host-API-Bindings) | `io.github.manakit.runtime` | `__manaHTTPBridge` adapter backed by `OkHttpClient` |
| [`ManaKeyValueStore`](Host-API-Bindings) | `io.github.manakit.store` | `ObjectStore` / `SecureStore` abstraction |
| [`ManaWebViewProvider`](Host-API-Bindings) | `io.github.manakit.webview` | `WebViewPage` abstraction |
