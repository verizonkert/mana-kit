# 01. Introduction

**Mana-Kit** brings Mana's JavaScript/TypeScript extension ecosystem to Android and JVM Kotlin applications, similar in spirit to `mihon-kit`.

## Why Mana-Kit?

Mana extensions are distributed as self-contained ES2020 JavaScript bundles (`.mana`) alongside a `sources.json` manifest. Instead of requiring a full browser WebView to run extension logic, Mana-Kit executes `.mana` bundles in an embedded **QuickJS** engine (`io.github.dokar3:quickjs-kt`) with Kotlin-backed host bridges for:

- **HTTP Networking** (`__manaHTTPBridge` via `OkHttpClient`)
- **Persistent & Secure Storage** (`ObjectStore` & `SecureStore`)
- **WebView Fallback / Custom Provider** (`WebViewPage`)
- **Image Transports** (`getCoverTransport` / `getPageTransport` via `Symbol.for("mana.http.image.v1")`)

## Capabilities

- Read any Mana repository (`sources.json`) and decode its 27-bit `ManaIntent` bitmask.
- Run both **Content/Chapter Sources** (e.g., `Komga`) and **Trackers** (e.g., `AniList`).
- Expose idiomatic Kotlin `suspend` functions returning typed `@Serializable` data classes.
