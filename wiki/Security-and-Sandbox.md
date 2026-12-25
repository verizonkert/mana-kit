# Security & Sandbox

- Each `.mana` bundle runs in its own QuickJS runtime instance without direct access to Android filesystem or Java reflection.
- Network requests flow exclusively through `ManaHttpBridge` (`OkHttpClient`), allowing apps to enforce custom timeouts, user-agents, or proxy/VPN rules.
- Sensitive credentials (`SecureStore`) should be backed by `EncryptedSharedPreferences` on Android via a custom `ManaStoreFactory`.
