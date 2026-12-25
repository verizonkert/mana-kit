# 06. Host API Bindings

Mana extensions expect four host globals inside the JS context:

| JS Global | Kotlin Implementation | Purpose |
| --- | --- | --- |
| `__manaHTTPBridge` | `ManaHttpBridge` | HTTP requests, body reading (UTF-8 / Base64), cancellation |
| `ObjectStore` | `ManaKeyValueStore` | Extension preferences & cached metadata |
| `SecureStore` | `ManaKeyValueStore` | API keys, passwords, OAuth tokens |
| `WebViewPage` | `ManaWebViewProvider` | Browser-rendered / Cloudflare-protected page loading |

## Store Semantics

Per Mana's runtime contract, `ObjectStore` and `SecureStore` implement:
- `get(key)` — returns the raw stored value (including `""`, `false`, `0`).
- `string(key)`, `boolean(key)`, `number(key)` — return `null` on missing keys **or** falsy values (`""`, `false`, `0`), and throw on type mismatches.
- `stringArray(key)` — returns `List<String>?` and throws if any element is not a string.
