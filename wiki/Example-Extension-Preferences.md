# Extension Preferences Example

```kotlin
// Read the extension's preference menu
val menu = komga.getPreferenceMenu()

// Update settings (IDs match the elements returned by getPreferenceMenu)
komga.triggerPreferenceChange("komga.server-url", JsonPrimitive("http://192.168.1.10:25600"))
komga.triggerPreferenceChange("komga.api-key", JsonPrimitive("your-api-key"))
```

For persistent storage on Android, provide a `ManaStoreFactory` returning `SharedPreferencesManaStore` (and `EncryptedSharedPreferences` for `createSecureStore`).
