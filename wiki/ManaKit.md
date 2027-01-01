# ManaKit

`io.github.manakit.ManaKit` is the primary facade for loading Mana repositories and instantiating extensions.

## Constructor

```kotlin
class ManaKit(
    val httpClient: OkHttpClient = OkHttpClient(),
    val storeFactory: ManaStoreFactory = InMemoryManaStoreFactory(),
    val webViewProvider: ManaWebViewProvider = HttpFallbackWebViewProvider(httpClient),
    val bundleStore: ManaBundleStore? = null,
    val json: Json = ManaRepositoryClient.DefaultJson,
    val logger: (String, String) -> Unit = { _, _ -> },
)
```

## Methods

- `suspend fun fetchRepository(repoUrl: String): ManaRepositoryManifest`
- `fun resolveAssetUrl(repoUrl: String, thumbnail: String?): String?`
- `fun resolveBundleUrl(repoUrl: String, extensionPath: String): String`
- `suspend fun loadExtension(repoUrl: String, manifest: ManaExtensionManifest, verifyHash: Boolean = false): ManaExtension`
- `suspend fun loadExtensionFromBundle(bundleJs: String, extensionId: String, manifest: ManaExtensionManifest? = null): ManaExtension`
- `suspend fun loadInstalledExtension(extensionId: String, manifest: ManaExtensionManifest? = null): ManaExtension?`
- `suspend fun checkForUpdates(repoUrl: String, installed: List<ManaInstalledExtension>): List<ManaExtensionUpdate>`
- `suspend fun checkForUpdates(repoUrls: List<String>, installed: List<ManaInstalledExtension>): List<ManaExtensionUpdate>`
- `suspend fun installExtension(repoUrl: String, manifest: ManaExtensionManifest, verifyHash: Boolean = false, maxBytes: Long = ..., onProgress: ...): String`
- `suspend fun updateExtension(update: ManaExtensionUpdate, ...): String`
- `suspend fun updateExtensions(updates: List<ManaExtensionUpdate>, ...): List<ManaBatchUpdateResult>`
- `suspend fun downloadUpdate(update: ManaExtensionUpdate, ...): String`
- `suspend fun loadUpdate(update: ManaExtensionUpdate, ...): ManaExtension`
