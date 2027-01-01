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

- `suspend fun fetchRepository(repoUrl: String, forceRefresh: Boolean = false): ManaRepositoryManifest`
- `suspend fun fetchRepositories(repoUrls: List<String>, forceRefresh: Boolean = false): Map<String, ManaRepositoryManifest>`
- `suspend fun fetchBundleMetadata(repoUrl: String, manifest: ManaExtensionManifest): ManaBundleMetadata?`
- `suspend fun fetchBundleMetadata(update: ManaExtensionUpdate): ManaBundleMetadata?`
- `fun resolveAssetUrl(repoUrl: String, thumbnail: String?): String?`
- `fun resolveBundleUrl(repoUrl: String, extensionPath: String): String`
- `suspend fun loadExtension(repoUrl: String, manifest: ManaExtensionManifest, verifyHash: Boolean = false): ManaExtension`
- `suspend fun loadExtensionFromBundle(bundleJs: String, extensionId: String, manifest: ManaExtensionManifest? = null): ManaExtension`
- `suspend fun loadInstalledExtension(extensionId: String, manifest: ManaExtensionManifest? = null): ManaExtension?`
- `suspend fun checkForUpdates(repoUrl: String, installed: List<ManaInstalledExtension>, forceRefresh: Boolean = false): List<ManaExtensionUpdate>`
- `suspend fun checkForUpdates(repoUrls: List<String>, installed: List<ManaInstalledExtension>, forceRefresh: Boolean = false): List<ManaExtensionUpdate>`
- `suspend fun installExtension(repoUrl: String, manifest: ManaExtensionManifest, verifyHash: Boolean = false, maxBytes: Long = ..., onProgress: ...): String`
- `suspend fun updateExtension(update: ManaExtensionUpdate, ...): String`
- `suspend fun updateExtensions(updates: List<ManaExtensionUpdate>, verifyHash: Boolean = false, includeBreaking: Boolean = true, maxBytes: Long = ..., onProgress: ...): List<ManaBatchUpdateResult>`
- `suspend fun downloadUpdate(update: ManaExtensionUpdate, ...): String`
- `suspend fun loadUpdate(update: ManaExtensionUpdate, ...): ManaExtension`
- `suspend fun hasPreviousVersion(extensionId: String): Boolean`
- `suspend fun rollbackExtension(extensionId: String): Boolean`
- `suspend fun listInstalledBundles(): List<String>`
- `suspend fun clearBundleCache(): Int`
