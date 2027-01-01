# 08. Extension Management

**Mana-Kit** provides built-in support for installing, updating, caching, and rolling back `.mana` extensions across one or more repositories.

## Checking for Updates

```kotlin
val manaKit = ManaKit(
    bundleStore = FileManaBundleStore(File(context.filesDir, "mana-bundles")),
)

// Check one or multiple repos (picks highest semver per extension ID)
val updates = manaKit.checkForUpdates(
    repoUrls = listOf(
        "https://dangobums.github.io/mana-extensions/main",
        "https://mana-core.github.io/Books",
    ),
    installed = listOf(
        ManaInstalledExtension(id = "anilist", version = "1.1.0", hash = "old-hash"),
        ManaInstalledExtension(id = "mc.bunkobon", version = "1.0.0"),
    ),
    forceRefresh = true,
)

// Badge count
val badgeCount = updates.size
```

Each `ManaExtensionUpdate` includes:
- `manifest` (`ManaExtensionManifest`)
- `repoUrl` (which repository provided the update)
- `installedVersion` / `installedHash`
- `reason` (`NEWER_VERSION` or `HASH_CHANGED`)
- `isBreakingChange` (`true` on major semver bumps like `1.x` → `2.0.0`)

## Pre-Download Metadata (`HEAD`)

```kotlin
val meta = manaKit.fetchBundleMetadata(update)
// meta?.contentLength, meta?.lastModified, meta?.eTag (null if server returns 405/501)
```

## Installing, Batch Updating & Rollback

```kotlin
// Batch update (skips breaking updates when includeBreaking = false)
val results = manaKit.updateExtensions(
    updates = updates,
    verifyHash = true,
    includeBreaking = false,
    onProgress = { item, bytesRead, totalBytes ->
        println("${item.manifest.id}: $bytesRead / $totalBytes")
    },
)

// Load from local disk cache (ObjectStore/SecureStore preferences are preserved)
val ext = manaKit.loadInstalledExtension("anilist")

// Reversible rollback to previous .mana.bak version
if (manaKit.hasPreviousVersion("anilist")) {
    manaKit.rollbackExtension("anilist")
}

// List or clear cached bundles
val installedIds = manaKit.listInstalledBundles()
manaKit.clearBundleCache()
```
