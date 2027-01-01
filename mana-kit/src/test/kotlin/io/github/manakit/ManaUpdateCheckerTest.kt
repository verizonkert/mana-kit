package io.github.manakit

import io.github.manakit.model.ManaInstalledExtension
import io.github.manakit.model.ManaUpdateReason
import io.github.manakit.repo.ManaRepositoryClient
import io.github.manakit.store.FileManaBundleStore
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest

class ManaUpdateCheckerTest {

    @Test
    fun `compareSemver handles multi-digit and prefixed versions`() {
        assertTrue(ManaRepositoryClient.compareSemver("1.10.0", "1.2.0") > 0)
        assertTrue(ManaRepositoryClient.compareSemver("v1.1.5", "1.1.4") > 0)
        assertEquals(0, ManaRepositoryClient.compareSemver("v1.0.4", "1.0.4"))
        assertTrue(ManaRepositoryClient.compareSemver("1.0.0", "1.0.1") < 0)
    }

    @Test
    fun `multi-repo checkForUpdates, bundle store, progress, maxBytes, and batch updateExtensions work`() = runBlocking {
        val bundleJs = """
            globalThis.Target = class Target {
              constructor() {
                this.info = { id: "ext.newer", name: "NewerExt", version: "1.3.0" };
              }
            };
        """.trimIndent()
        val bundleHash = MessageDigest.getInstance("SHA-256")
            .digest(bundleJs.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        val repo1Json = """
            {
              "repositoryName": "Repo One",
              "sources": [
                { "id": "ext.newer", "name": "NewerExt", "version": "1.2.0", "path": "NewerExt", "environment": "source", "intents": 0, "hash": "old" },
                { "id": "ext.broken", "name": "BrokenExt", "version": "1.1.0", "path": "BrokenExt", "environment": "source", "intents": 0 }
              ]
            }
        """.trimIndent()

        val repo2Json = """
            {
              "repositoryName": "Repo Two",
              "sources": [
                { "id": "ext.newer", "name": "NewerExt", "version": "1.3.0", "path": "NewerExt", "environment": "source", "intents": 0, "hash": "$bundleHash" },
                { "id": "ext.hash", "name": "HashExt", "version": "1.0.0", "path": "HashExt", "environment": "source", "intents": 0, "hash": "new-hash" }
              ]
            }
        """.trimIndent()

        val server1 = MockWebServer()
        server1.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.requestUrl?.encodedPath) {
                "/sources.json" -> MockResponse().setResponseCode(200).setBody(repo1Json)
                "/sources/BrokenExt.mana" -> MockResponse().setResponseCode(500)
                else -> MockResponse().setResponseCode(404)
            }
        }

        val server2 = MockWebServer()
        server2.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.requestUrl?.encodedPath) {
                "/sources.json" -> MockResponse().setResponseCode(200).setBody(repo2Json)
                "/sources/NewerExt.mana" -> MockResponse().setResponseCode(200).setBody(bundleJs)
                else -> MockResponse().setResponseCode(404)
            }
        }

        server1.start()
        server2.start()
        val tempDir = Files.createTempDirectory("mana-bundles-test").toFile()

        try {
            val repo1Url = server1.url("").toString().trimEnd('/')
            val repo2Url = server2.url("").toString().trimEnd('/')
            val bundleStore = FileManaBundleStore(tempDir)
            val manaKit = ManaKit(bundleStore = bundleStore)

            val updates = manaKit.checkForUpdates(
                repoUrls = listOf(repo1Url, repo2Url),
                installed = listOf(
                    ManaInstalledExtension(id = "ext.newer", version = "1.1.0", hash = "old"),
                    ManaInstalledExtension(id = "ext.broken", version = "1.0.0"),
                    ManaInstalledExtension(id = "ext.hash", version = "1.0.0", hash = "old-hash"),
                ),
            )

            assertEquals(3, updates.size)
            val newer = updates.first { it.manifest.id == "ext.newer" }
            assertEquals("1.3.0", newer.manifest.version)
            assertEquals(repo2Url, newer.repoUrl)
            assertEquals(ManaUpdateReason.NEWER_VERSION, newer.reason)

            val hashOnly = updates.first { it.manifest.id == "ext.hash" }
            assertEquals(ManaUpdateReason.HASH_CHANGED, hashOnly.reason)

            // Verify maxBytes guard rejects oversized download
            var tooBigRejected = false
            try {
                manaKit.downloadUpdate(newer, maxBytes = 10)
            } catch (_: IOException) {
                tooBigRejected = true
            }
            assertTrue("Expected maxBytes guard to reject oversized bundle", tooBigRejected)

            // Verify batch update continues when one item fails and reports progress
            var progressCalls = 0
            val batchResults = manaKit.updateExtensions(
                updates = updates.filter { it.manifest.id != "ext.hash" },
                verifyHash = true,
                onProgress = { _, read, _ -> if (read > 0) progressCalls++ },
            )
            assertTrue(progressCalls > 0)
            assertEquals(2, batchResults.size)
            assertTrue(batchResults.first { it.update.manifest.id == "ext.newer" }.success)
            assertFalse(batchResults.first { it.update.manifest.id == "ext.broken" }.success)

            // Verify atomic disk bundle store saved ext.newer and can load it offline
            assertTrue(bundleStore.hasBundle("ext.newer"))
            val loaded = manaKit.loadInstalledExtension("ext.newer", newer.manifest)
            assertNotNull(loaded)
            loaded!!.use { ext ->
                assertEquals("1.3.0", ext.getInfo().version)
            }
            assertTrue(bundleStore.deleteBundle("ext.newer"))
            assertFalse(bundleStore.hasBundle("ext.newer"))
        } finally {
            server1.shutdown()
            server2.shutdown()
            tempDir.deleteRecursively()
        }
    }
}
