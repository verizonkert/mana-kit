# ManaExtension

`io.github.manakit.extension.ManaExtension` wraps a loaded `Target` instance and implements `Closeable`.

## Metadata & Capabilities

- `val manifest: ManaExtensionManifest?`
- `suspend fun getInfo(): ManaSourceInfo`
- `suspend fun hasMethod(name: String): Boolean`
- `suspend fun isTracker(): Boolean`

## Source Methods

- `suspend fun getSectionsForPage(pageId: String = "home"): List<ManaPageSection>`
- `suspend fun resolvePageSection(pageId: String = "home", sectionId: String): ManaPageSection`
- `suspend fun getSearchForm(): ManaForm`
- `suspend fun getSortOptions(): List<ManaSortOption>`
- `suspend fun validateSearchForm(filters: Map<String, JsonElement> = emptyMap()): ManaFormValidationResult`
- `suspend fun search(request: ManaSearchRequest): ManaPagedSearchResult`
- `suspend fun getContent(contentId: String, context: ManaSourceContext? = null): ManaContent`
- `suspend fun getChapters(contentId: String): List<ManaChapter>`
- `suspend fun getChapterData(contentId: String, chapterId: String): ManaChapterData`
- `suspend fun handleURL(url: String): ManaDeepLinkContext?`
- `suspend fun fetchCover(url: String): ManaImageResponse`
- `suspend fun fetchPage(url: String): ManaImageResponse`

## Preferences, Auth & Tracker Methods

- `suspend fun getPreferenceMenu(): ManaForm`
- `suspend fun triggerPreferenceChange(fieldId: String, value: JsonElement?)`
- `suspend fun triggerPreferenceAction(buttonId: String)`
- `suspend fun getAuthenticatedUser(): ManaUser?`
- `suspend fun handleBasicAuth(usernameOrEmail: String, password: String)`
- `suspend fun getOAuthRequestURL(): ManaOAuthURL?`
- `suspend fun handleOAuthCallback(callbackUrl: String)`
- `suspend fun handleUserSignOut()`
- `suspend fun getStatusOptions(): List<ManaTrackerStatusOption>`
- `suspend fun getTrackEntry(contentId: String): ManaTrackEntry?`
- `suspend fun didUpdateStatus(contentId: String, status: String)`
- `suspend fun didUpdateLastReadChapter(contentId: String, chapter: Double? = null, volume: Double? = null)`
- `suspend fun getEntryForm(contentId: String): ManaForm`
- `suspend fun didSubmitEntryForm(contentId: String, form: Map<String, JsonElement>)`
- `suspend fun removeTracking(contentId: String)`
- `suspend fun getLibraryPageLinks(): List<ManaPageLinkLabel>`
