# 10. Development & Testing

## Running the Test Suite

```bash
gradle :mana-kit:testDebugUnitTest --console=plain
```

## Included Tests

- `ManaIntentTest` — Verifies 27-bit intent decoding against `AniList` (`4202041`) and `Komga` (`115555577`).
- `ManaStoreTest` — Verifies `InMemoryManaStore` falsy-returns-null and type-mismatch-throws behavior.
- `QuickJsSmokeTest` — Verifies `asyncFunction` and top-level `await` in `quickjs-kt`.
- `ManaLiveRepositoryTest` — Fetches `https://dangobums.github.io/mana-extensions/main/sources.json`, loads `AniList.mana` & `Komga.mana`, and runs live `search` and `getContent` calls.
- `ManaAllExtensionsContractTest` — Runs contract checks across all extensions in `dangobums/mana-extensions`.
- `ManaBooksRepoTest` — Loads and probes all 17 book/novel extensions in `https://mana-core.github.io/Books`.
- `ManaKomgaMockTest` — Exercises Komga preferences, chapters, chapter pages, and cover/page image transports against `MockWebServer`.
- `ManaUpdateCheckerTest` — Verifies semver comparison, multi-repo update checks, `maxBytes` guard, `onProgress` callbacks, batch `updateExtensions`, and `FileManaBundleStore` atomic swaps.

## Building the Release AAR

```bash
gradle :mana-kit:assembleRelease --console=plain
```
