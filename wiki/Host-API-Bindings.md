# Host API Bindings

## `ManaHttpBridge`
Implements `__manaHTTPBridge.send(message)` using `OkHttpClient`:
- `0` (`OP_FETCH`): Executes HTTP request (`GET/HEAD/POST/PUT/PATCH/DELETE/OPTIONS`), supports `bodyKind = 3` (Base64 bytes), custom `timeoutMs`, and stores response bytes keyed by `bodyID`.
- `1` (`OP_READ`): Reads `bodyID` as strict UTF-8 or Base64 (`reader = 1`).
- `2` (`OP_RELEASE`): Frees `bodyID`.
- `3` (`OP_CANCEL`): Cancels in-flight `OkHttp` call by `requestID`.
- `4` (`OP_CREATE_BODY`): Stores Base64 bytes as a new `bodyID`.

## `ManaKeyValueStore` & `ManaStoreFactory`
- `InMemoryManaStore` / `InMemoryManaStoreFactory`: Thread-safe in-memory default.
- `SharedPreferencesManaStore`: Persists JSON-encoded values in Android `SharedPreferences` (or `EncryptedSharedPreferences` for `SecureStore`).

## `ManaBundleStore` & `FileManaBundleStore`
- `FileManaBundleStore(directory)`: Stores `<extensionId>.mana` bundles on disk with per-extension `Mutex` locking, SHA-256 verification, and atomic `.mana.tmp` → `.mana` replacement.

## `ManaWebViewProvider`
- `create(): ManaWebViewPage` returning a page with `goto(url)`, `evaluateScript(script)`, and `close()`.
- Default: `HttpFallbackWebViewProvider`.
