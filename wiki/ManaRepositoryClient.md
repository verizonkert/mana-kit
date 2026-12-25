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

- `suspend fun fetchRepository(repoUrl: String): ManaRepositoryManifest` — Fetches `<repoUrl>/sources.json`.
- `suspend fun downloadBundle(repoUrl: String, manifest: ManaExtensionManifest, verifyHash: Boolean = false): String` — Downloads `<repoUrl>/sources/<path>.mana` and optionally verifies its SHA-256 hash.
- `fun resolveBundleUrl(repoUrl: String, extensionPath: String): String`
- `fun resolveAssetUrl(repoUrl: String, thumbnail: String?): String?`
