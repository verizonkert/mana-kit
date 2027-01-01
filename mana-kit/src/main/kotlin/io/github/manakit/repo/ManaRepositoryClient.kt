package io.github.manakit.repo

import io.github.manakit.model.ManaExtensionManifest
import io.github.manakit.model.ManaExtensionUpdate
import io.github.manakit.model.ManaInstalledExtension
import io.github.manakit.model.ManaRepositoryManifest
import io.github.manakit.model.ManaUpdateReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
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
     * Enforces [maxBytes] (default 32 MB) and optionally reports `(bytesRead, totalBytes)` via [onProgress].
     */
    suspend fun downloadBundle(
        repoUrl: String,
        manifest: ManaExtensionManifest,
        verifyHash: Boolean = false,
        maxBytes: Long = DEFAULT_MAX_BUNDLE_BYTES,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
    ): String = withContext(Dispatchers.IO) {
        val url = resolveBundleUrl(repoUrl, manifest.path)
        val bytes = executeGetBytes(url, maxBytes = maxBytes, onProgress = onProgress)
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

    /**
     * Fetches `<repoUrl>/sources.json` and returns updates for any [installed] extensions
     * that have a newer semver version or a changed bundle hash.
     */
    suspend fun checkForUpdates(
        repoUrl: String,
        installed: List<ManaInstalledExtension>,
    ): List<ManaExtensionUpdate> {
        if (installed.isEmpty()) return emptyList()
        val repo = fetchRepository(repoUrl)
        return findUpdates(repoUrl, repo.sources, installed)
    }

    /**
     * Checks across multiple [repoUrls] in one call, picking the highest semver per extension ID.
     */
    suspend fun checkForUpdates(
        repoUrls: List<String>,
        installed: List<ManaInstalledExtension>,
    ): List<ManaExtensionUpdate> {
        if (installed.isEmpty() || repoUrls.isEmpty()) return emptyList()
        val bestById = linkedMapOf<String, ManaExtensionUpdate>()
        for (repoUrl in repoUrls) {
            val repo = fetchRepository(repoUrl)
            for (candidate in findUpdates(repoUrl, repo.sources, installed)) {
                val existing = bestById[candidate.manifest.id]
                if (existing == null || compareSemver(candidate.manifest.version, existing.manifest.version) > 0) {
                    bestById[candidate.manifest.id] = candidate
                }
            }
        }
        return bestById.values.toList()
    }

    /**
     * Convenience overload accepting a map of `extensionId -> installedVersion`.
     */
    suspend fun checkForUpdates(
        repoUrl: String,
        installedVersions: Map<String, String>,
    ): List<ManaExtensionUpdate> =
        checkForUpdates(
            repoUrl = repoUrl,
            installed = installedVersions.map { (id, ver) -> ManaInstalledExtension(id = id, version = ver) },
        )

    suspend fun checkForUpdates(
        repoUrls: List<String>,
        installedVersions: Map<String, String>,
    ): List<ManaExtensionUpdate> =
        checkForUpdates(
            repoUrls = repoUrls,
            installed = installedVersions.map { (id, ver) -> ManaInstalledExtension(id = id, version = ver) },
        )

    fun findUpdates(
        repoUrl: String,
        remoteSources: List<ManaExtensionManifest>,
        installed: List<ManaInstalledExtension>,
    ): List<ManaExtensionUpdate> {
        val normalizedRepo = normalizeRepoUrl(repoUrl)
        val byId = installed.associateBy { it.id }
        val updates = mutableListOf<ManaExtensionUpdate>()
        for (remote in remoteSources) {
            val local = byId[remote.id] ?: continue
            val cmp = compareSemver(remote.version, local.version)
            when {
                cmp > 0 -> updates += ManaExtensionUpdate(
                    manifest = remote,
                    repoUrl = normalizedRepo,
                    installedVersion = local.version,
                    installedHash = local.hash,
                    reason = ManaUpdateReason.NEWER_VERSION,
                )
                cmp == 0 && !local.hash.isNullOrBlank() && !remote.hash.isNullOrBlank() &&
                    !remote.hash.equals(local.hash, ignoreCase = true) -> updates += ManaExtensionUpdate(
                    manifest = remote,
                    repoUrl = normalizedRepo,
                    installedVersion = local.version,
                    installedHash = local.hash,
                    reason = ManaUpdateReason.HASH_CHANGED,
                )
            }
        }
        return updates
    }

    private fun normalizeRepoUrl(repoUrl: String): String =
        repoUrl.trim().trimEnd('/').removeSuffix("/sources.json")

    private fun executeGetText(url: String): String =
        executeGetBytes(url, maxBytes = DEFAULT_MAX_BUNDLE_BYTES, onProgress = null).toString(Charsets.UTF_8)

    private fun executeGetBytes(
        url: String,
        maxBytes: Long = DEFAULT_MAX_BUNDLE_BYTES,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
    ): ByteArray {
        val request = Request.Builder().url(url).get().build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} fetching $url")
            }
            val body = response.body ?: throw IOException("Empty response body from $url")
            val contentLength = body.contentLength()
            if (maxBytes > 0 && contentLength > maxBytes) {
                throw IOException("Response from $url ($contentLength bytes) exceeds maxBytes ($maxBytes)")
            }
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var totalRead = 0L
            body.byteStream().use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    totalRead += read
                    if (maxBytes > 0 && totalRead > maxBytes) {
                        throw IOException("Response from $url exceeded maxBytes ($maxBytes)")
                    }
                    out.write(buffer, 0, read)
                    onProgress?.invoke(totalRead, contentLength)
                }
            }
            return out.toByteArray()
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val DEFAULT_MAX_BUNDLE_BYTES = 32L * 1024L * 1024L // 32 MB

        val DefaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        /**
         * Compares two version strings (e.g. `"1.2.10"` vs `"1.2.3"`, ignoring a leading `'v'`).
         * Returns `> 0` if [a] is newer than [b], `< 0` if older, `0` if equal.
         */
        fun compareSemver(a: String, b: String): Int {
            val partsA = parseVersionParts(a)
            val partsB = parseVersionParts(b)
            val max = maxOf(partsA.size, partsB.size)
            for (i in 0 until max) {
                val va = partsA.getOrElse(i) { 0 }
                val vb = partsB.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }

        private fun parseVersionParts(version: String): List<Int> =
            version.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .split('.')
                .map { it.toIntOrNull() ?: 0 }
    }
}
