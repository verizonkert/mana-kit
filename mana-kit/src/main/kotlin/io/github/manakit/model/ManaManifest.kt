package io.github.manakit.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Root manifest served at `<repoUrl>/sources.json`.
 */
@Serializable
data class ManaRepositoryManifest(
    val repositoryName: String = "",
    val thumbnail: String? = null,
    val sources: List<ManaExtensionManifest> = emptyList(),
)

/**
 * Metadata for a single extension entry inside `sources.json`.
 */
@Serializable
data class ManaExtensionManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val website: String? = null,
    val rating: Int = ManaCatalogRating.SAFE,
    val supportedLanguages: List<String> = emptyList(),
    val thumbnail: String? = null,
    val developers: List<ManaDeveloper> = emptyList(),
    val path: String,
    val environment: String = "source",
    val intents: Int = 0,
    val hash: String? = null,
) {
    val isTracker: Boolean
        get() = environment.equals("tracker", ignoreCase = true)

    val decodedIntents: Set<ManaIntent>
        get() = ManaIntent.decode(intents)
}

@Serializable
data class ManaDeveloper(
    val name: String,
    val github: String? = null,
    val website: String? = null,
)

@Serializable
data class ManaInstalledExtension(
    val id: String,
    val version: String,
    val hash: String? = null,
)

enum class ManaUpdateReason {
    NEWER_VERSION,
    HASH_CHANGED,
}

data class ManaExtensionUpdate(
    val manifest: ManaExtensionManifest,
    val repoUrl: String,
    val installedVersion: String,
    val installedHash: String? = null,
    val reason: ManaUpdateReason,
    val isBreakingChange: Boolean = false,
)

data class ManaBundleMetadata(
    val contentLength: Long? = null,
    val lastModified: String? = null,
    val eTag: String? = null,
)

data class ManaBatchUpdateResult(
    val update: ManaExtensionUpdate,
    val success: Boolean,
    val bundleJs: String? = null,
    val error: Throwable? = null,
)

object ManaCatalogRating {
    const val SAFE = 0
    const val MIXED = 1
    const val EXPLICIT = 2
}

/**
 * 27-bit intent bitmask layout used by `@mana-app/dev` in `sources.json`.
 */
enum class ManaIntent(val bit: Int, val jsName: String) {
    @SerialName("preferenceMenuBuilder")
    PREFERENCE_MENU_BUILDER(0, "preferenceMenuBuilder"),
    REQUIRES_SETUP(1, "requiresSetup"),
    RETIRED(2, "retired"),
    PAGE_LINK_RESOLVER(3, "pageLinkResolver"),
    LIBRARY_PAGE_LINK_PROVIDER(4, "libraryPageLinkProvider"),
    AUTHENTICATABLE(5, "authenticatable"),
    BASIC_AUTH(6, "basicAuth"),
    BASIC_AUTH_USES_EMAIL(7, "basicAuthUsesEmail"),
    WEBVIEW_AUTH(8, "webviewAuth"),
    OAUTH_AUTH(9, "oauthAuth"),
    PROVIDES_SEARCH(10, "providesSearch"),
    PROVIDES_SEARCH_FORM(11, "providesSearchForm"),
    PROVIDES_SEARCH_SORT_OPTIONS(12, "providesSearchSortOptions"),
    CHAPTER_EVENT_HANDLER(13, "chapterEventHandler"),
    CONTENT_EVENT_HANDLER(14, "contentEventHandler"),
    LIBRARY_SYNC_HANDLER(15, "librarySyncHandler"),
    PAGE_READ_HANDLER(16, "pageReadHandler"),
    PROGRESS_SYNC_HANDLER(17, "progressSyncHandler"),
    GROUPED_UPDATE_FETCHER(18, "groupedUpdateFetcher"),
    REDRAWING_HANDLER(19, "redrawingHandler"),
    CHAPTERS_IN_CONTENT(20, "chaptersInContent"),
    PROVIDES_CHAPTERS(21, "providesChapters"),
    CAN_HANDLE_URL(22, "canHandleURL"),
    ALLOWS_MULTIPLE_INSTANCES(23, "allowsMultipleInstances"),
    REQUIRES_AUTHENTICATION_TO_ACCESS_CONTENT(24, "requiresAuthenticationToAccessContent"),
    COVER_TRANSPORT(25, "coverTransport"),
    PAGE_TRANSPORT(26, "pageTransport");

    companion object {
        fun decode(mask: Int): Set<ManaIntent> =
            entries.filterTo(mutableSetOf()) { ((mask shr it.bit) and 1) == 1 }

        fun has(mask: Int, intent: ManaIntent): Boolean =
            ((mask shr intent.bit) and 1) == 1
    }
}
