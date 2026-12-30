package io.github.manakit.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
data class ManaSourceInfo(
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val website: String? = null,
    val rating: Int = ManaCatalogRating.SAFE,
    val supportedLanguages: List<String> = emptyList(),
    val thumbnail: String? = null,
    val developers: List<ManaDeveloper> = emptyList(),
)

@Serializable
data class ManaBadge(
    val text: String,
)

@Serializable
data class ManaOption(
    val id: String,
    val title: String,
)

@Serializable
data class ManaSortOption(
    val id: String,
    val title: String,
    val isOrderable: Boolean = false,
    val defaultAscending: Boolean? = null,
)

@Serializable
data class ManaSearchRequest(
    val page: Int = 1,
    val query: String? = null,
    val listId: String? = null,
    val sortOption: ManaSortOption? = null,
    val sortAscending: Boolean? = null,
    val filters: JsonObject? = null,
)

@Serializable
data class ManaPageLink(
    val request: ManaSearchRequest? = null,
    val url: String? = null,
)

@Serializable
data class ManaPageLinkLabel(
    val title: String,
    val subtitle: String? = null,
    val link: ManaPageLink? = null,
)

@Serializable
data class ManaTrackProgress(
    val lastReadChapter: Double = 0.0,
    val maxAvailableChapter: Double? = null,
    val lastReadVolume: Double? = null,
)

@Serializable
data class ManaTrackEntry(
    val status: String,
    val progress: ManaTrackProgress = ManaTrackProgress(),
)

@Serializable
data class ManaTrackProgressUpdate(
    val chapter: Double? = null,
    val volume: Double? = null,
)

@Serializable
data class ManaTrackerStatusOption(
    val id: String,
    val title: String,
    val isDefault: Boolean = false,
)

@Serializable
data class ManaHighlight(
    val id: String,
    val title: String,
    val cover: String? = null,
    val subtitle: String? = null,
    val badge: ManaBadge? = null,
    val link: ManaPageLink? = null,
    val contentRating: Int? = null,
    val entry: ManaTrackEntry? = null,
)

@Serializable
data class ManaPagedSearchResult(
    val results: List<ManaHighlight> = emptyList(),
    val isLastPage: Boolean = true,
)

@Serializable
data class ManaPageSection(
    val id: String = "",
    val title: String = "",
    val subtitle: String? = null,
    val style: Int? = null,
    val hasMore: Boolean = false,
    val items: List<ManaHighlight>? = null,
)

@Serializable
data class ManaTag(
    val id: String,
    val title: String,
)

@Serializable
data class ManaChapter(
    val chapterId: String,
    val number: Double,
    val index: Int,
    val date: String? = null,
    val language: String = "en_US",
    val title: String? = null,
    val volume: Double? = null,
    val scanlator: String? = null,
    val webUrl: String? = null,
)

@Serializable
data class ManaContent(
    val title: String,
    val cover: String? = null,
    val contentRating: Int? = null,
    val webUrl: String? = null,
    val status: Int? = null,
    val summary: String? = null,
    val tags: List<ManaTag> = emptyList(),
    val contentType: Int? = null,
    val recommendedPanelMode: Int? = null,
    val additionalInfo: List<JsonObject> = emptyList(),
    val trackerInfo: Map<String, String> = emptyMap(),
    val chapters: List<ManaChapter>? = null,
)

@Serializable
data class ManaChapterPage(
    val url: String? = null,
    val raw: String? = null,
    val index: Int? = null,
)

@Serializable
data class ManaChapterDocument(
    val status: Int = 200,
    val url: String? = null,
    val contentType: String = "",
    val base64: String = "",
) {
    fun decodeBytes(): ByteArray =
        try {
            android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
        } catch (_: Throwable) {
            java.util.Base64.getDecoder().decode(base64)
        }

    fun decodeText(): String = decodeBytes().toString(Charsets.UTF_8)
}

@Serializable
data class ManaChapterData(
    val pages: List<ManaChapterPage> = emptyList(),
    val document: ManaChapterDocument? = null,
)

@Serializable
data class ManaSourceContext(
    val origin: Int? = null,
    val allowedContentRatings: List<Int>? = null,
)

@Serializable
data class ManaDeepLinkContext(
    val content: ManaHighlight? = null,
    val link: ManaPageLink? = null,
)

@Serializable
data class ManaUser(
    val handle: String,
    val displayName: String? = null,
    val avatar: String? = null,
)

@Serializable
data class ManaOAuthURL(
    val url: String,
    val callbackScheme: String,
    val params: Map<String, String> = emptyMap(),
)

@Serializable
data class ManaFormValidationResult(
    val valid: Boolean,
    val message: String? = null,
)

/**
 * Dynamic form structure returned by `getPreferenceMenu`, `getEntryForm`, and `getSearchForm`.
 * Sections and fields are preserved as [JsonElement] so callers can inspect all UI element types.
 */
@Serializable
data class ManaForm(
    val sections: List<JsonObject> = emptyList(),
)
