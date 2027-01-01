package io.github.manakit.repo

import io.github.manakit.model.ManaBundleMetadata
import io.github.manakit.model.ManaExtensionManifest
import io.github.manakit.model.ManaExtensionUpdate
import io.github.manakit.model.ManaInstalledExtension
import io.github.manakit.model.ManaRepositoryManifest
import io.github.manakit.model.ManaUpdateReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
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
     * Set [forceRefresh] to bypass any HTTP cache (`CacheControl.FORCE_NETWORK`).
     */
    suspend fun fetchRepository(
        repoUrl: String,
        forceRefresh: Boolean = false,
    ): ManaRepositoryManifest = withContext(Dispatchers.IO) {
        val normalized = normalizeRepoUrl(repoUrl)
        val url = "$normalized/sources.json"
        val body = executeGetText(url, forceRefresh = forceRefresh)
        json.decodeFromString(ManaRepositoryManifest.serializer(), body)
    }

    /**
     * Fetches `sources.json` for each URL in [repoUrls], returning a map of normalized repo URL to manifest.
     */
    suspend fun fetchRepositories(
        repoUrls: List<String>,
        forceRefresh: Boolean = false,
    ): Map<String, ManaRepositoryManifest> = linkedMapOf<String, ManaRepositoryManifest>().apply {
        for (repoUrl in repoUrls) {
            val normalized = normalizeRepoUrl(repoUrl)
            put(normalized, fetchRepository(normalized, forceRefresh = forceRefresh))
        }
    }

    /**
     * Performs a lightweight HTTP `HEAD` request to read bundle size and cache headers.
     * Returns `null` gracefully if the server responds with `405 Method Not Allowed` or `501 Not Implemented`.
     */
    suspend fun fetchBundleMetadata(
        repoUrl: String,
        manifest: ManaExtensionManifest,
    ): ManaBundleMetadata? = withContext(Dispatchers.IO) {
        val url = resolveBundleUrl(repoUrl, manifest.path)
        val request = Request.Builder().url(url).head().build()
        httpClient.newCall(request).execute().use { response ->
            if (response.code == 405 || response.code == 501) {
                return@withContext null
            }
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} checking metadata for $url")
            }
            val length = response.header("Content-Length")?.toLongOrNull()
            ManaBundleMetadata(
                contentLength = length,
                lastModified = response.header("Last-Modified"),
                eTag = response.header("ETag"),
            )
        }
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
        maxRetries: Int = DEFAULT_MAX_RETRIES,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
    ): String = withContext(Dispatchers.IO) {
        val url = resolveBundleUrl(repoUrl, manifest.path)
        val bytes = executeGetBytes(
            url = url,
            maxBytes = maxBytes,
            maxRetries = maxRetries,
            onProgress = onProgress,
        )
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
        forceRefresh: Boolean = false,
    ): List<ManaExtensionUpdate> {
        if (installed.isEmpty()) return emptyList()
        val repo = fetchRepository(repoUrl, forceRefresh = forceRefresh)
        return findUpdates(repoUrl, repo.sources, installed)
    }

    /**
     * Checks across multiple [repoUrls] in one call, picking the highest semver per extension ID.
     */
    suspend fun checkForUpdates(
        repoUrls: List<String>,
        installed: List<ManaInstalledExtension>,
        forceRefresh: Boolean = false,
    ): List<ManaExtensionUpdate> {
        if (installed.isEmpty() || repoUrls.isEmpty()) return emptyList()
        val bestById = linkedMapOf<String, ManaExtensionUpdate>()
        for (repoUrl in repoUrls) {
            val repo = fetchRepository(repoUrl, forceRefresh = forceRefresh)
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
        forceRefresh: Boolean = false,
    ): List<ManaExtensionUpdate> =
        checkForUpdates(
            repoUrl = repoUrl,
            installed = installedVersions.map { (id, ver) -> ManaInstalledExtension(id = id, version = ver) },
            forceRefresh = forceRefresh,
        )

    suspend fun checkForUpdates(
        repoUrls: List<String>,
        installedVersions: Map<String, String>,
        forceRefresh: Boolean = false,
    ): List<ManaExtensionUpdate> =
        checkForUpdates(
            repoUrls = repoUrls,
            installed = installedVersions.map { (id, ver) -> ManaInstalledExtension(id = id, version = ver) },
            forceRefresh = forceRefresh,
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
                    isBreakingChange = isMajorBump(remote.version, local.version),
                )
                cmp == 0 && !local.hash.isNullOrBlank() && !remote.hash.isNullOrBlank() &&
                    !remote.hash.equals(local.hash, ignoreCase = true) -> updates += ManaExtensionUpdate(
                    manifest = remote,
                    repoUrl = normalizedRepo,
                    installedVersion = local.version,
                    installedHash = local.hash,
                    reason = ManaUpdateReason.HASH_CHANGED,
                    isBreakingChange = false,
                )
            }
        }
        return updates
    }

    private fun normalizeRepoUrl(repoUrl: String): String =
        repoUrl.trim().trimEnd('/').removeSuffix("/sources.json")

    private suspend fun executeGetText(
        url: String,
        forceRefresh: Boolean = false,
    ): String = executeGetBytes(
        url = url,
        maxBytes = DEFAULT_MAX_BUNDLE_BYTES,
        maxRetries = DEFAULT_MAX_RETRIES,
        forceRefresh = forceRefresh,
        onProgress = null,
    ).toString(Charsets.UTF_8)

    private suspend fun executeGetBytes(
        url: String,
        maxBytes: Long = DEFAULT_MAX_BUNDLE_BYTES,
        maxRetries: Int = DEFAULT_MAX_RETRIES,
        forceRefresh: Boolean = false,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
    ): ByteArray {
        var attempt = 0
        var lastError: IOException? = null
        while (attempt <= maxRetries) {
            try {
                return executeSingleGetBytes(url, maxBytes, forceRefresh, onProgress)
            } catch (e: NonRetryableIoException) {
                throw e.cause ?: e
            } catch (e: IOException) {
                lastError = e
                if (attempt >= maxRetries) break
                attempt++
                delay(DEFAULT_RETRY_DELAY_MS * attempt)
            }
        }
        throw lastError ?: IOException("Failed to fetch $url")
    }

    private fun executeSingleGetBytes(
        url: String,
        maxBytes: Long,
        forceRefresh: Boolean,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)?,
    ): ByteArray {
        val builder = Request.Builder().url(url).get()
        if (forceRefresh) {
            builder.cacheControl(CacheControl.FORCE_NETWORK)
        }
        httpClient.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val err = IOException("HTTP ${response.code} fetching $url")
                if (response.code in 400..499) throw NonRetryableIoException(err)
                throw err
            }
            val body = response.body ?: throw IOException("Empty response body from $url")
            val contentLength = body.contentLength()
            if (maxBytes > 0 && contentLength > maxBytes) {
                throw NonRetryableIoException(
                    IOException("Response from $url ($contentLength bytes) exceeds maxBytes ($maxBytes)")
                )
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
                        throw NonRetryableIoException(
                            IOException("Response from $url exceeded maxBytes ($maxBytes)")
                        )
                    }
                    out.write(buffer, 0, read)
                    onProgress?.invoke(totalRead, contentLength)
                }
            }
            return out.toByteArray()
        }
    }

    private class NonRetryableIoException(cause: Throwable) : IOException(cause.message, cause)

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val DEFAULT_MAX_BUNDLE_BYTES = 32L * 1024L * 1024L // 32 MB
        const val DEFAULT_MAX_RETRIES = 2
        const val DEFAULT_RETRY_DELAY_MS = 300L

        val DefaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        fun isMajorBump(remoteVersion: String, localVersion: String): Boolean {
            val remoteMajor = parseVersionParts(remoteVersion).firstOrNull() ?: 0
            val localMajor = parseVersionParts(localVersion).firstOrNull() ?: 0
            return remoteMajor > localMajor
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
