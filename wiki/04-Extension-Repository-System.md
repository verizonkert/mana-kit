# 04. Extension Repository System

A Mana repository is hosted at a base URL (for example, `https://dangobums.github.io/mana-extensions/main`) and serves:

- `<repoUrl>/sources.json` — Repository metadata and extension list.
- `<repoUrl>/assets/<thumbnail>` — Extension icons and repository thumbnail.
- `<repoUrl>/sources/<path>.mana` — Self-contained ES2020 JavaScript bundle for each extension.

## Using `ManaRepositoryClient`

```kotlin
val manaKit = ManaKit()
val repo = manaKit.fetchRepository("https://dangobums.github.io/mana-extensions/main")

for (ext in repo.sources) {
    val iconUrl = manaKit.resolveAssetUrl("https://dangobums.github.io/mana-extensions/main", ext.thumbnail)
    val bundleUrl = manaKit.resolveBundleUrl("https://dangobums.github.io/mana-extensions/main", ext.path)
    println("${ext.name} v${ext.version} (${ext.environment}) -> $bundleUrl")
}
```

Pass `verifyHash = true` to `manaKit.loadExtension(repoUrl, manifest, verifyHash = true)` to verify the downloaded bundle's SHA-256 hex digest against `manifest.hash`.

## Checking & Applying Extension Updates

```kotlin
val updates = manaKit.checkForUpdates(
    repoUrls = listOf("https://dangobums.github.io/mana-extensions/main", "https://mana-core.github.io/Books"),
    installedVersions = mapOf("anilist" to "1.1.0"),
)

val results = manaKit.updateExtensions(
    updates = updates,
    verifyHash = true,
    onProgress = { update, read, total -> println("${update.manifest.id}: $read / $total") },
)
```
