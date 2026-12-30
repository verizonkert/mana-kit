# Supported Extensions

## `dangobums/mana-extensions` (`https://dangobums.github.io/mana-extensions/main`)

| Extension | ID | Environment | Version | Status |
| --- | --- | --- | --- | --- |
| **AniList** | `anilist` | `tracker` | `1.1.5` | Verified (search, content, sections, OAuth URL, status options, URL handling, cover fetch) |
| **Komga** | `komga` | `source` | `1.0.4` | Verified (preferences, search form, sort options, sections, content, chapters, pages, cover/page transports via mock server) |

## `mana-core/Books` (`https://mana-core.github.io/Books`)

All **17** extensions load without JS runtime errors:

| Extension | ID | Version | Verification Result |
| --- | --- | --- | --- |
| **ArchiveOfOurOwn** | `mc.archiveofourown` | `1.0.1` | Full pass (`search`, `getContent`, `getChapterData` HTML) |
| **Bunkobon** | `mc.bunkobon` | `1.0.0` | Full pass (`search`, `getContent`, `getChapterData` EPUB) |
| **Cyrisia** | `mc.cyrisia` | `1.0.1` | Full pass (`search`, `getContent`, `getChapterData` HTML) |
| **Gutenberg** | `mc.gutenberg` | `1.0.0` | Full pass (`search`, `getContent`, `getChapterData` EPUB) |
| **InternetArchive** | `mc.internetarchive` | `1.0.0` | Full pass (`search`, `getContent`, `getChapterData` EPUB) |
| **LNori** | `mc.lnori` | `1.0.1` | Full pass (`search`, `getContent`, `getChapterData` HTML) |
| **NovelFire** | `mc.novelfire` | `1.0.1` | Full pass (`search`, `getContent`, `getChapterData` HTML) |
| **Noveli** | `mc.noveli` | `1.0.0` | Full pass (`search`, `getContent`, `getChapterData` HTML) |
| **ScribbleHub** | `mc.scribblehub` | `1.0.1` | Full pass (`search`, `getContent`, `getChapterData` HTML) |
| **WebNovel** | `mc.webnovel` | `1.0.0` | Full pass (`search`, `getContent`, `getChapterData` HTML) |
| **XNovel** | `mc.xnovel` | `1.0.0` | Full pass (`search`, `getContent`, `getChapterData` HTML) |
| **NovelDex** | `mc.noveldex` | `1.0.0` | Loaded; `search` + `getContent` passed (`chapters=null`) |
| **ZLibrary** | `mc.zlibrary` | `1.0.1` | Loaded; `getSearchForm`/`getSortOptions`/`getSectionsForPage` passed (`search` requires sign-in) |
| **NovelArchive** | `mc.novel-archive` | `1.0.1` | Loaded; `getSearchForm`/`getSortOptions`/`getSectionsForPage` passed (`search` Cloudflare-protected) |
| **AnnasArchive** | `mc.annas-archive` | `1.0.1` | Loaded; `getSearchForm`/`getSortOptions`/`getSectionsForPage` passed (upstream HTTP 404 on search) |
| **ChikariNovels** | `mc.chikari-novels` | `1.0.1` | Loaded; `getSearchForm`/`getSortOptions`/`getSectionsForPage` passed (upstream HTTP 422 on search) |
| **NovelBuddy** | `mc.novelbuddy` | `1.0.1` | Loaded; `getSearchForm`/`getSortOptions`/`getSectionsForPage` passed (0 results on test query) |
