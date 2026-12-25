package io.github.manakit

import io.github.manakit.extension.ManaExtension
import io.github.manakit.model.ManaExtensionManifest
import io.github.manakit.model.ManaRepositoryManifest
import io.github.manakit.repo.ManaRepositoryClient
import io.github.manakit.runtime.ManaHttpBridge
import io.github.manakit.runtime.ManaQuickJsRuntime
import io.github.manakit.store.InMemoryManaStoreFactory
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
    val json: Json = ManaRepositoryClient.DefaultJson,
    val logger: (String, String) -> Unit = { _, _ -> },
) {
    val repositoryClient = ManaRepositoryClient(httpClient = httpClient, json = json)

    suspend fun fetchRepository(repoUrl: String): ManaRepositoryManifest =
        repositoryClient.fetchRepository(repoUrl)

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
