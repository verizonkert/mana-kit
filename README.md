# mana-kit

An Android Kotlin library kit for loading and executing Mana extension repositories (`sources.json` + `.mana` JavaScript bundles) such as [dangobums/mana-extensions](https://github.com/dangobums/mana-extensions) and [mana-core/Books](https://mana-core.github.io/Books), similar in spirit to `mihon-kit`.

## Features

- **Repository Reader & Updater (`ManaRepositoryClient`)**: Fetches `sources.json` (`fetchRepository`, `fetchRepositories`, `forceRefresh = true`), decodes the 27-bit `ManaIntent` bitmask, fetches pre-download `HEAD` metadata (`fetchBundleMetadata` with `405`/`501` fallback), checks single or multiple repositories for updates (`checkForUpdates` with `isBreakingChange` major-bump detection), and streams `.mana` downloads with automatic retry (`maxRetries`), progress callbacks (`onProgress`), size limits (`maxBytes`), and optional SHA-256 verification.
- **Disk Bundle Cache & Rollback (`ManaBundleStore` / `FileManaBundleStore`)**: Stores `.mana` files locally with per-extension `Mutex` locking, SHA-256 checks, atomic `.mana.tmp` → `.mana` replacement, and reversible `.mana.bak` backups; supports `installExtension`, `updateExtension`, `updateExtensions` (with `includeBreaking` filter), `loadInstalledExtension`, `hasPreviousVersion`, `rollbackExtension`, `listInstalledBundles`, and `clearBundleCache`.
- **In-Process QuickJS Runtime (`ManaQuickJsRuntime`)**: Executes `.mana` ES2020 bundles via `quickjs-kt` with full Mana host bridges:
  - `__manaHTTPBridge` backed by `OkHttpClient` (Fetch, Read UTF-8/Base64, Release, Cancel, CreateBody)
  - `ObjectStore` & `SecureStore` (`InMemoryManaStore`, `SharedPreferencesManaStore`, or custom `ManaStoreFactory`)
  - `WebViewPage` (`ManaWebViewProvider` hook for Android `WebView`, with an HTTP fallback)
  - `moment` (`moment.min.js`), `Buffer` polyfill, `setTimeout` / `clearTimeout` / `setInterval` / `clearInterval` / `console`
- **Typed Source & Tracker API (`ManaExtension`)**:
  - Discovery & Search: `getSectionsForPage`, `resolvePageSection`, `getSearchForm`, `getSortOptions`, `validateSearchForm`, `search`
  - Content & Chapters: `getContent`, `getChapters`, `getChapterData` (both image `pages` and EPUB/PDF/HTML `document` via `ManaChapterDocument`), `handleURL`
  - Image Transports: `fetchCover`, `fetchPage` (routes through `getCoverTransport` / `getPageTransport` when implemented)
  - Preferences & Auth: `getPreferenceMenu`, `triggerPreferenceChange`, `triggerPreferenceAction`, `getAuthenticatedUser`, `handleBasicAuth`, `getOAuthRequestURL`, `handleOAuthCallback`, `handleUserSignOut`
  - Tracker: `getStatusOptions`, `getTrackEntry`, `didUpdateStatus`, `didUpdateLastReadChapter`, `getEntryForm`, `didSubmitEntryForm`, `removeTracking`, `getLibraryPageLinks`

## Usage

```kotlin
val manaKit = ManaKit()
val repoUrl = "https://dangobums.github.io/mana-extensions/main"

val repo = manaKit.fetchRepository(repoUrl)
val anilistManifest = repo.sources.first { it.id == "anilist" }

manaKit.loadExtension(repoUrl, anilistManifest).use { anilist ->
    val results = anilist.search(ManaSearchRequest(page = 1, query = "Berserk"))
    val content = anilist.getContent(results.results.first().id)
}
```

## Build & Test

```bash
gradle :mana-kit:testDebugUnitTest :mana-kit:assembleRelease
```
