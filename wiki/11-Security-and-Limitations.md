# 11. Security & Limitations

## Security & Isolation

- **Per-Extension Isolation:** Each `ManaExtension` creates its own `QuickJs` context and `ManaHttpBridge`, with per-extension `ObjectStore` and `SecureStore` namespaces (`extensionId`).
- **Encrypted Storage on Android:** Use `SharedPreferencesManaStore` backed by `EncryptedSharedPreferences` for `createSecureStore(extensionId)` in production Android apps so API keys and OAuth tokens are encrypted at rest.
- **Bundle Integrity:** Pass `verifyHash = true` to `ManaKit.loadExtension(...)` to verify SHA-256 hashes when provided by `sources.json`.

## Known Limitations

- **WebView Challenges:** The default `HttpFallbackWebViewProvider` only performs plain HTTP `GET` requests and supports `document.documentElement.outerHTML`. Sites requiring interactive JS/Cloudflare challenges need an Android `android.webkit.WebView` implementation of `ManaWebViewProvider`.
- **Console Logging:** `console.log`/`warn`/`error` are forwarded to the `logger` callback passed to `ManaKit(...)` (no-op by default).
