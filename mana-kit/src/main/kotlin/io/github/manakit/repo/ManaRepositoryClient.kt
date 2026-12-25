package io.github.manakit.repo

import io.github.manakit.model.ManaExtensionManifest
import io.github.manakit.model.ManaRepositoryManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.MessageDigest

/**
 * Reads Mana extension repositories (`sources.json`) and downloads `.mana` JS bundles.
 */
class ManaRepositoryClient(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val json: Json = DefaultJson,
) {
    /**
     * Fetches and parses `<repoUrl>/sources.json`.
     * Example `repoUrl`: `https://dangobums.github.io/mana-extensions/main`
     */
    suspend fun fetchRepository(repoUrl: String): ManaRepositoryManifest = withContext(Dispatchers.IO) {
        val normalized = normalizeRepoUrl(repoUrl)
        val url = "$normalized/sources.json"
        val body = executeGetText(url)
        json.decodeFromString(ManaRepositoryManifest.serializer(), body)
    }

    /**
     * Downloads the `.mana` JavaScript bundle for [manifest] from `<repoUrl>/sources/<path>.mana`.
     */
    suspend fun downloadBundle(
        repoUrl: String,
        manifest: ManaExtensionManifest,
        verifyHash: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        val url = resolveBundleUrl(repoUrl, manifest.path)
        val bytes = executeGetBytes(url)
        if (verifyHash && !manifest.hash.isNullOrBlank()) {
            val actual = sha256Hex(bytes)
            if (!actual.equals(manifest.hash, ignoreCase = true)) {
                throw IOException(
                    "Hash mismatch for ${manifest.name} (${manifest.id}): expected ${manifest.hash}, got $actual"
                )
            }
        }
        bytes.toString(Charsets.UTF_8)
    }

    fun resolveBundleUrl(repoUrl: String, extensionPath: String): String {
        val normalized = normalizeRepoUrl(repoUrl)
        val cleanPath = extensionPath.removePrefix("/").removeSuffix(".mana")
        return "$normalized/sources/$cleanPath.mana"
    }

    fun resolveAssetUrl(repoUrl: String, thumbnail: String?): String? {
        if (thumbnail.isNullOrBlank()) return null
        if (thumbnail.startsWith("http://") || thumbnail.startsWith("https://")) return thumbnail
        val normalized = normalizeRepoUrl(repoUrl)
        return "$normalized/assets/${thumbnail.removePrefix("/")}"
    }

    private fun normalizeRepoUrl(repoUrl: String): String =
        repoUrl.trim().trimEnd('/').removeSuffix("/sources.json")

    private fun executeGetText(url: String): String = executeGetBytes(url).toString(Charsets.UTF_8)

    private fun executeGetBytes(url: String): ByteArray {
        val request = Request.Builder().url(url).get().build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} fetching $url")
            }
            return response.body?.bytes()
                ?: throw IOException("Empty response body from $url")
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        val DefaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
    }
}
