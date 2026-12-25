package io.github.manakit.extension

import android.util.Base64
import io.github.manakit.model.ManaChapter
import io.github.manakit.model.ManaChapterData
import io.github.manakit.model.ManaContent
import io.github.manakit.model.ManaDeepLinkContext
import io.github.manakit.model.ManaExtensionManifest
import io.github.manakit.model.ManaForm
import io.github.manakit.model.ManaFormValidationResult
import io.github.manakit.model.ManaOAuthURL
import io.github.manakit.model.ManaPageLinkLabel
import io.github.manakit.model.ManaPageSection
import io.github.manakit.model.ManaPagedSearchResult
import io.github.manakit.model.ManaSearchRequest
import io.github.manakit.model.ManaSortOption
import io.github.manakit.model.ManaSourceContext
import io.github.manakit.model.ManaSourceInfo
import io.github.manakit.model.ManaTrackEntry
import io.github.manakit.model.ManaTrackProgressUpdate
import io.github.manakit.model.ManaTrackerStatusOption
import io.github.manakit.model.ManaUser
import io.github.manakit.runtime.ManaQuickJsRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.Closeable
import java.io.IOException

data class ManaImageResponse(
    val status: Int,
    val contentType: String,
    val bytes: ByteArray,
)

@Serializable
private data class JsImageBridgeResult(
    val useDirectHttp: Boolean = false,
    val status: Int = 0,
    val contentType: String = "",
    val base64: String = "",
)

/**
 * High-level Kotlin wrapper around a loaded `.mana` extension (`Target` instance).
 * Supports both Content/Chapter Sources and Trackers.
 */
class ManaExtension internal constructor(
    val manifest: ManaExtensionManifest?,
    private val runtime: ManaQuickJsRuntime,
    private val httpClient: OkHttpClient,
    private val json: Json,
) : Closeable {

    suspend fun getInfo(): ManaSourceInfo {
        val raw = runtime.getPropertyJson("info")
        return json.decodeFromString(ManaSourceInfo.serializer(), raw)
    }

    suspend fun hasMethod(name: String): Boolean = runtime.hasMethod(name)

    suspend fun isTracker(): Boolean =
        manifest?.isTracker ?: (
            hasMethod("getContent") &&
                hasMethod("search") &&
                hasMethod("didUpdateLastReadChapter") &&
                hasMethod("didUpdateStatus") &&
                hasMethod("getEntryForm") &&
                hasMethod("didSubmitEntryForm")
            )

    // ── Discovery & Search ────────────────────────────────────────────────

    suspend fun getSectionsForPage(pageId: String = "home"): List<ManaPageSection> {
        val arg = buildJsonObject { put("id", pageId) }
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(arg)))
        val raw = runtime.callMethodJson("getSectionsForPage", argsJson)
        return json.decodeFromString(ListSerializer(ManaPageSection.serializer()), raw)
    }

    suspend fun resolvePageSection(pageId: String = "home", sectionId: String): ManaPageSection {
        val pageArg = buildJsonObject { put("id", pageId) }
        val sectionArg = JsonPrimitive(sectionId)
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(pageArg, sectionArg)))
        val raw = runtime.callMethodJson("resolvePageSection", argsJson)
        return json.decodeFromString(ManaPageSection.serializer(), raw)
    }

    suspend fun getSearchForm(): ManaForm {
        val raw = runtime.callMethodJson("getSearchForm")
        return json.decodeFromString(ManaForm.serializer(), raw)
    }

    suspend fun getSortOptions(): List<ManaSortOption> {
        val raw = runtime.callMethodJson("getSortOptions")
        return json.decodeFromString(ListSerializer(ManaSortOption.serializer()), raw)
    }

    suspend fun validateSearchForm(filters: Map<String, JsonElement> = emptyMap()): ManaFormValidationResult {
        val arg = buildJsonObject { put("filters", JsonObject(filters)) }
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(arg)))
        val raw = runtime.callMethodJson("validateSearchForm", argsJson)
        return json.decodeFromString(ManaFormValidationResult.serializer(), raw)
    }

    suspend fun search(request: ManaSearchRequest): ManaPagedSearchResult {
        val reqElement = json.encodeToJsonElement(ManaSearchRequest.serializer(), request)
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(reqElement)))
        val raw = runtime.callMethodJson("search", argsJson)
        return json.decodeFromString(ManaPagedSearchResult.serializer(), raw)
    }

    // ── Content & Chapters ────────────────────────────────────────────────

    suspend fun getContent(contentId: String, context: ManaSourceContext? = null): ManaContent {
        val args = buildList {
            add(JsonPrimitive(contentId))
            if (context != null) {
                add(json.encodeToJsonElement(ManaSourceContext.serializer(), context))
            }
        }
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(args))
        val raw = runtime.callMethodJson("getContent", argsJson)
        return json.decodeFromString(ManaContent.serializer(), raw)
    }

    suspend fun getChapters(contentId: String): List<ManaChapter> {
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(JsonPrimitive(contentId))))
        val raw = runtime.callMethodJson("getChapters", argsJson)
        return json.decodeFromString(ListSerializer(ManaChapter.serializer()), raw)
    }

    suspend fun getChapterData(contentId: String, chapterId: String): ManaChapterData {
        val argsJson = json.encodeToString(
            JsonArray.serializer(),
            JsonArray(listOf(JsonPrimitive(contentId), JsonPrimitive(chapterId)))
        )
        val raw = runtime.callMethodJson("getChapterData", argsJson)
        return json.decodeFromString(ManaChapterData.serializer(), raw)
    }

    suspend fun handleURL(url: String): ManaDeepLinkContext? {
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(JsonPrimitive(url))))
        val raw = runtime.callMethodJson("handleURL", argsJson)
        if (raw == "null") return null
        return json.decodeFromString(ManaDeepLinkContext.serializer(), raw)
    }

    // ── Image Transports ──────────────────────────────────────────────────

    suspend fun fetchCover(url: String): ManaImageResponse = fetchImage(ORIGIN_COVER, url)

    suspend fun fetchPage(url: String): ManaImageResponse = fetchImage(ORIGIN_PAGE, url)

    private suspend fun fetchImage(origin: Int, url: String): ManaImageResponse {
        val raw = runtime.fetchImageJson(origin, url)
        val parsed = json.decodeFromString(JsImageBridgeResult.serializer(), raw)
        if (!parsed.useDirectHttp) {
            return ManaImageResponse(
                status = parsed.status,
                contentType = parsed.contentType,
                bytes = decodeBase64(parsed.base64),
            )
        }
        return withContext(Dispatchers.IO) {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} fetching image $url")
                }
                ManaImageResponse(
                    status = resp.code,
                    contentType = resp.header("Content-Type") ?: "",
                    bytes = bytes,
                )
            }
        }
    }

    // ── Preferences & Auth ────────────────────────────────────────────────

    suspend fun getPreferenceMenu(): ManaForm {
        val raw = runtime.callMethodJson("getPreferenceMenu")
        return json.decodeFromString(ManaForm.serializer(), raw)
    }

    suspend fun triggerPreferenceChange(fieldId: String, value: JsonElement?) {
        val valueJson = json.encodeToString(JsonElement.serializer(), value ?: JsonNull)
        runtime.triggerPreferenceChange(fieldId, valueJson)
    }

    suspend fun triggerPreferenceAction(buttonId: String) {
        runtime.triggerPreferenceAction(buttonId)
    }

    suspend fun getAuthenticatedUser(): ManaUser? {
        val raw = runtime.callMethodJson("getAuthenticatedUser")
        if (raw == "null") return null
        return json.decodeFromString(ManaUser.serializer(), raw)
    }

    suspend fun handleBasicAuth(usernameOrEmail: String, password: String) {
        val argsJson = json.encodeToString(
            JsonArray.serializer(),
            JsonArray(listOf(JsonPrimitive(usernameOrEmail), JsonPrimitive(password)))
        )
        runtime.callMethodJson("handleBasicAuth", argsJson)
    }

    suspend fun getOAuthRequestURL(): ManaOAuthURL? {
        if (!hasMethod("getOAuthRequestURL")) return null
        val raw = runtime.callMethodJson("getOAuthRequestURL")
        if (raw == "null") return null
        return json.decodeFromString(ManaOAuthURL.serializer(), raw)
    }

    suspend fun handleOAuthCallback(callbackUrl: String) {
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(JsonPrimitive(callbackUrl))))
        runtime.callMethodJson("handleOAuthCallback", argsJson)
    }

    suspend fun handleUserSignOut() {
        runtime.callMethodJson("handleUserSignOut")
    }

    // ── Tracker ───────────────────────────────────────────────────────────

    suspend fun getStatusOptions(): List<ManaTrackerStatusOption> {
        val raw = runtime.callMethodJson("getStatusOptions")
        return json.decodeFromString(ListSerializer(ManaTrackerStatusOption.serializer()), raw)
    }

    suspend fun getTrackEntry(contentId: String): ManaTrackEntry? {
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(JsonPrimitive(contentId))))
        val raw = runtime.callMethodJson("getTrackEntry", argsJson)
        if (raw == "null") return null
        return json.decodeFromString(ManaTrackEntry.serializer(), raw)
    }

    suspend fun didUpdateStatus(contentId: String, status: String) {
        val argsJson = json.encodeToString(
            JsonArray.serializer(),
            JsonArray(listOf(JsonPrimitive(contentId), JsonPrimitive(status)))
        )
        runtime.callMethodJson("didUpdateStatus", argsJson)
    }

    suspend fun didUpdateLastReadChapter(
        contentId: String,
        chapter: Double? = null,
        volume: Double? = null,
    ) {
        val updateEl = json.encodeToJsonElement(
            ManaTrackProgressUpdate.serializer(),
            ManaTrackProgressUpdate(chapter = chapter, volume = volume)
        )
        val argsJson = json.encodeToString(
            JsonArray.serializer(),
            JsonArray(listOf(JsonPrimitive(contentId), updateEl))
        )
        runtime.callMethodJson("didUpdateLastReadChapter", argsJson)
    }

    suspend fun getEntryForm(contentId: String): ManaForm {
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(JsonPrimitive(contentId))))
        val raw = runtime.callMethodJson("getEntryForm", argsJson)
        return json.decodeFromString(ManaForm.serializer(), raw)
    }

    suspend fun didSubmitEntryForm(contentId: String, form: Map<String, JsonElement>) {
        val argsJson = json.encodeToString(
            JsonArray.serializer(),
            JsonArray(listOf(JsonPrimitive(contentId), JsonObject(form)))
        )
        runtime.callMethodJson("didSubmitEntryForm", argsJson)
    }

    suspend fun removeTracking(contentId: String) {
        val argsJson = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(JsonPrimitive(contentId))))
        runtime.callMethodJson("removeTracking", argsJson)
    }

    suspend fun getLibraryPageLinks(): List<ManaPageLinkLabel> {
        val raw = runtime.callMethodJson("getLibraryPageLinks")
        return json.decodeFromString(ListSerializer(ManaPageLinkLabel.serializer()), raw)
    }

    override fun close() {
        runtime.close()
    }

    private fun decodeBase64(value: String): ByteArray =
        try {
            Base64.decode(value, Base64.DEFAULT)
        } catch (_: Throwable) {
            java.util.Base64.getDecoder().decode(value)
        }

    companion object {
        private const val ORIGIN_COVER = 1
        private const val ORIGIN_PAGE = 2
    }
}
