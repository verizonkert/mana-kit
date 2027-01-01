package io.github.manakit

import io.github.manakit.extension.ManaExtension
import io.github.manakit.model.ManaBatchUpdateResult
import io.github.manakit.model.ManaBundleMetadata
import io.github.manakit.model.ManaExtensionManifest
import io.github.manakit.model.ManaExtensionUpdate
import io.github.manakit.model.ManaInstalledExtension
import io.github.manakit.model.ManaRepositoryManifest
import io.github.manakit.repo.ManaRepositoryClient
import io.github.manakit.runtime.ManaHttpBridge
import io.github.manakit.runtime.ManaQuickJsRuntime
import io.github.manakit.store.InMemoryManaStoreFactory
import io.github.manakit.store.ManaBundleStore
import io.github.manakit.store.ManaStoreFactory
import io.github.manakit.webview.HttpFallbackWebViewProvider
import io.github.manakit.webview.ManaWebViewProvider
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Entry point for loading Mana extension repositories and running `.mana` bundles on Android/JVM.
 *
 * Example:
 * ```kotlin
 * val manaKit = ManaKit()
 * val repo = manaKit.fetchRepository("https://dangobums.github.io/mana-extensions/main")
 * val anilist = manaKit.loadExtension(
 *     repoUrl = "https://dangobums.github.io/mana-extensions/main",
 *     manifest = repo.sources.first { it.id == "anilist" },
 * )
 * val results = anilist.search(ManaSearchRequest(page = 1, query = "Berserk"))
 * ```
 */
class ManaKit(
    val httpClient: OkHttpClient = OkHttpClient(),
    val storeFactory: ManaStoreFactory = InMemoryManaStoreFactory(),
    val webViewProvider: ManaWebViewProvider = HttpFallbackWebViewProvider(httpClient),
    val bundleStore: ManaBundleStore? = null,
    val json: Json = ManaRepositoryClient.DefaultJson,
    val logger: (String, String) -> Unit = { _, _ -> },
) {
    val repositoryClient = ManaRepositoryClient(httpClient = httpClient, json = json)

    suspend fun fetchRepository(
        repoUrl: String,
        forceRefresh: Boolean = false,
    ): ManaRepositoryManifest = repositoryClient.fetchRepository(repoUrl, forceRefresh = forceRefresh)

    suspend fun fetchRepositories(
        repoUrls: List<String>,
        forceRefresh: Boolean = false,
    ): Map<String, ManaRepositoryManifest> =
        repositoryClient.fetchRepositories(repoUrls, forceRefresh = forceRefresh)

    suspend fun fetchBundleMetadata(
        repoUrl: String,
        manifest: ManaExtensionManifest,
    ): ManaBundleMetadata? = repositoryClient.fetchBundleMetadata(repoUrl, manifest)

    suspend fun fetchBundleMetadata(update: ManaExtensionUpdate): ManaBundleMetadata? =
        repositoryClient.fetchBundleMetadata(update.repoUrl, update.manifest)

    suspend fun checkForUpdates(
        repoUrl: String,
        installed: List<ManaInstalledExtension>,
        forceRefresh: Boolean = false,
    ): List<ManaExtensionUpdate> =
        repositoryClient.checkForUpdates(repoUrl, installed, forceRefresh = forceRefresh)

    suspend fun checkForUpdates(
        repoUrls: List<String>,
        installed: List<ManaInstalledExtension>,
        forceRefresh: Boolean = false,
    ): List<ManaExtensionUpdate> =
        repositoryClient.checkForUpdates(repoUrls, installed, forceRefresh = forceRefresh)

    suspend fun checkForUpdates(
        repoUrl: String,
        installedVersions: Map<String, String>,
        forceRefresh: Boolean = false,
    ): List<ManaExtensionUpdate> =
        repositoryClient.checkForUpdates(repoUrl, installedVersions, forceRefresh = forceRefresh)

    suspend fun checkForUpdates(
        repoUrls: List<String>,
        installedVersions: Map<String, String>,
        forceRefresh: Boolean = false,
    ): List<ManaExtensionUpdate> =
        repositoryClient.checkForUpdates(repoUrls, installedVersions, forceRefresh = forceRefresh)

    suspend fun downloadUpdate(
        update: ManaExtensionUpdate,
        verifyHash: Boolean = false,
        maxBytes: Long = ManaRepositoryClient.DEFAULT_MAX_BUNDLE_BYTES,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
    ): String = repositoryClient.downloadBundle(
        repoUrl = update.repoUrl,
        manifest = update.manifest,
        verifyHash = verifyHash,
        maxBytes = maxBytes,
        onProgress = onProgress,
    )

    suspend fun installExtension(
        repoUrl: String,
        manifest: ManaExtensionManifest,
        verifyHash: Boolean = false,
        maxBytes: Long = ManaRepositoryClient.DEFAULT_MAX_BUNDLE_BYTES,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
    ): String {
        val bundleJs = repositoryClient.downloadBundle(
            repoUrl = repoUrl,
            manifest = manifest,
            verifyHash = verifyHash,
            maxBytes = maxBytes,
            onProgress = onProgress,
        )
        bundleStore?.saveBundle(
            extensionId = manifest.id,
            bundleJs = bundleJs,
            expectedSha256 = if (verifyHash) manifest.hash else null,
        )
        return bundleJs
    }

    suspend fun updateExtension(
        update: ManaExtensionUpdate,
        verifyHash: Boolean = false,
        maxBytes: Long = ManaRepositoryClient.DEFAULT_MAX_BUNDLE_BYTES,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
    ): String = installExtension(
        repoUrl = update.repoUrl,
        manifest = update.manifest,
        verifyHash = verifyHash,
        maxBytes = maxBytes,
        onProgress = onProgress,
    )

    /**
     * Applies a batch of [updates] independently, returning per-extension success/failure results
     * so one failed download does not abort the remaining updates.
     */
    suspend fun updateExtensions(
        updates: List<ManaExtensionUpdate>,
        verifyHash: Boolean = false,
        includeBreaking: Boolean = true,
        maxBytes: Long = ManaRepositoryClient.DEFAULT_MAX_BUNDLE_BYTES,
        onProgress: ((update: ManaExtensionUpdate, bytesRead: Long, totalBytes: Long) -> Unit)? = null,
    ): List<ManaBatchUpdateResult> {
        val filtered = if (includeBreaking) updates else updates.filterNot { it.isBreakingChange }
        return filtered.map { update ->
            try {
                val bundleJs = updateExtension(
                    update = update,
                    verifyHash = verifyHash,
                    maxBytes = maxBytes,
                    onProgress = onProgress?.let { cb -> { read, total -> cb(update, read, total) } },
                )
                ManaBatchUpdateResult(update = update, success = true, bundleJs = bundleJs)
            } catch (t: Throwable) {
                ManaBatchUpdateResult(update = update, success = false, error = t)
            }
        }
    }

    suspend fun hasPreviousVersion(extensionId: String): Boolean =
        bundleStore?.hasPreviousVersion(extensionId) ?: false

    suspend fun rollbackExtension(extensionId: String): Boolean =
        bundleStore?.rollback(extensionId) ?: false

    suspend fun listInstalledBundles(): List<String> =
        bundleStore?.listBundles() ?: emptyList()

    suspend fun clearBundleCache(): Int =
        bundleStore?.clearAll() ?: 0

    suspend fun loadUpdate(
        update: ManaExtensionUpdate,
        verifyHash: Boolean = false,
        maxBytes: Long = ManaRepositoryClient.DEFAULT_MAX_BUNDLE_BYTES,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
    ): ManaExtension {
        val bundleJs = updateExtension(update, verifyHash = verifyHash, maxBytes = maxBytes, onProgress = onProgress)
        return loadExtensionFromBundle(
            bundleJs = bundleJs,
            extensionId = update.manifest.id,
            manifest = update.manifest,
        )
    }

    /**
     * Loads a previously installed `.mana` bundle from [bundleStore], returning `null` if not cached.
     */
    suspend fun loadInstalledExtension(
        extensionId: String,
        manifest: ManaExtensionManifest? = null,
    ): ManaExtension? {
        val bundleJs = bundleStore?.readBundle(extensionId) ?: return null
        return loadExtensionFromBundle(
            bundleJs = bundleJs,
            extensionId = extensionId,
            manifest = manifest,
        )
    }

    fun resolveAssetUrl(repoUrl: String, thumbnail: String?): String? =
        repositoryClient.resolveAssetUrl(repoUrl, thumbnail)

    fun resolveBundleUrl(repoUrl: String, extensionPath: String): String =
        repositoryClient.resolveBundleUrl(repoUrl, extensionPath)

    suspend fun loadExtension(
        repoUrl: String,
        manifest: ManaExtensionManifest,
        verifyHash: Boolean = false,
    ): ManaExtension {
        val bundleJs = repositoryClient.downloadBundle(repoUrl, manifest, verifyHash = verifyHash)
        return loadExtensionFromBundle(
            bundleJs = bundleJs,
            extensionId = manifest.id,
            manifest = manifest,
        )
    }

    suspend fun loadExtensionFromBundle(
        bundleJs: String,
        extensionId: String,
        manifest: ManaExtensionManifest? = null,
    ): ManaExtension {
        val httpBridge = ManaHttpBridge(httpClient = httpClient, json = json)
        val objectStore = storeFactory.createObjectStore(extensionId)
        val secureStore = storeFactory.createSecureStore(extensionId)
        val runtime = ManaQuickJsRuntime.create(
            bundleJs = bundleJs,
            httpBridge = httpBridge,
            objectStore = objectStore,
            secureStore = secureStore,
            webViewProvider = webViewProvider,
            json = json,
            logger = logger,
        )
        return ManaExtension(
            manifest = manifest,
            runtime = runtime,
            httpClient = httpClient,
            json = json,
        )
    }
}
