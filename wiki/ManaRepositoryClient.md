# ManaRepositoryClient

`io.github.manakit.repo.ManaRepositoryClient` reads Mana extension repositories (`sources.json`) and downloads `.mana` bundles.

## Constructor

```kotlin
class ManaRepositoryClient(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val json: Json = DefaultJson,
)
```

## Methods

- `suspend fun fetchRepository(repoUrl: String, forceRefresh: Boolean = false): ManaRepositoryManifest` — Fetches `<repoUrl>/sources.json`.
- `suspend fun fetchRepositories(repoUrls: List<String>, forceRefresh: Boolean = false): Map<String, ManaRepositoryManifest>`
- `suspend fun fetchBundleMetadata(repoUrl: String, manifest: ManaExtensionManifest): ManaBundleMetadata?` — `HEAD` metadata (`405`/`501` returns `null`).
- `suspend fun downloadBundle(repoUrl: String, manifest: ManaExtensionManifest, verifyHash: Boolean = false, maxBytes: Long = DEFAULT_MAX_BUNDLE_BYTES, maxRetries: Int = DEFAULT_MAX_RETRIES, onProgress: ((Long, Long) -> Unit)? = null): String` — Downloads `<repoUrl>/sources/<path>.mana` with retry, size guard, progress callback, and optional SHA-256 verification.
- `suspend fun checkForUpdates(repoUrl: String, installed: List<ManaInstalledExtension>, forceRefresh: Boolean = false): List<ManaExtensionUpdate>`
- `suspend fun checkForUpdates(repoUrls: List<String>, installed: List<ManaInstalledExtension>, forceRefresh: Boolean = false): List<ManaExtensionUpdate>` — Checks multiple repos and picks the highest semver per extension ID.
- `fun resolveBundleUrl(repoUrl: String, extensionPath: String): String`
- `fun resolveAssetUrl(repoUrl: String, thumbnail: String?): String?`
- `ManaRepositoryClient.compareSemver(a, b)`
