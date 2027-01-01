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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

class ManaUpdateCheckerTest {

    @Test
    fun `compareSemver handles multi-digit and prefixed versions`() {
        assertTrue(ManaRepositoryClient.compareSemver("1.10.0", "1.2.0") > 0)
        assertTrue(ManaRepositoryClient.compareSemver("v1.1.5", "1.1.4") > 0)
        assertEquals(0, ManaRepositoryClient.compareSemver("v1.0.4", "1.0.4"))
        assertTrue(ManaRepositoryClient.compareSemver("1.0.0", "1.0.1") < 0)
        assertTrue(ManaRepositoryClient.isMajorBump("2.0.0", "1.9.0"))
        assertFalse(ManaRepositoryClient.isMajorBump("1.9.0", "1.2.0"))
    }

    @Test
    fun `multi-repo, retry, HEAD metadata, breaking filter, and reversible rollback work`() = runBlocking {
        val bundleV1 = """
            globalThis.Target = class Target {
              constructor() {
                this.info = { id: "ext.newer", name: "NewerExt", version: "1.1.0" };
              }
            };
        """.trimIndent()
        val bundleV2 = """
            globalThis.Target = class Target {
              constructor() {
                this.info = { id: "ext.newer", name: "NewerExt", version: "1.3.0" };
              }
            };
        """.trimIndent()
        val bundleV2Hash = MessageDigest.getInstance("SHA-256")
            .digest(bundleV2.toByteArray(Charsets.UTF_8))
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
                { "id": "ext.newer", "name": "NewerExt", "version": "1.3.0", "path": "NewerExt", "environment": "source", "intents": 0, "hash": "$bundleV2Hash" },
                { "id": "ext.major", "name": "MajorExt", "version": "2.0.0", "path": "MajorExt", "environment": "source", "intents": 0 },
                { "id": "ext.hash", "name": "HashExt", "version": "1.0.0", "path": "HashExt", "environment": "source", "intents": 0, "hash": "new-hash" }
              ]
            }
        """.trimIndent()

        val newerAttempts = AtomicInteger(0)
        val server1 = MockWebServer()
        server1.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.requestUrl?.encodedPath == "/sources.json" ->
                    MockResponse().setResponseCode(200).setBody(repo1Json)
                request.method == "HEAD" && request.requestUrl?.encodedPath == "/sources/BrokenExt.mana" ->
                    MockResponse().setResponseCode(405)
                request.requestUrl?.encodedPath == "/sources/BrokenExt.mana" ->
                    MockResponse().setResponseCode(404)
                else -> MockResponse().setResponseCode(404)
            }
        }

        val server2 = MockWebServer()
        server2.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.requestUrl?.encodedPath == "/sources.json" ->
                    MockResponse().setResponseCode(200).setBody(repo2Json)
                request.method == "HEAD" && request.requestUrl?.encodedPath == "/sources/NewerExt.mana" ->
                    MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Length", bundleV2.toByteArray(Charsets.UTF_8).size)
                        .addHeader("ETag", "\"v2-etag\"")
                        .addHeader("Last-Modified", "Fri, 01 Jan 2027 00:00:00 GMT")
                request.requestUrl?.encodedPath == "/sources/NewerExt.mana" -> {
                    // Fail first attempt with 503 to verify transient retry succeeds on attempt 2
                    if (newerAttempts.incrementAndGet() == 1) {
                        MockResponse().setResponseCode(503)
                    } else {
                        MockResponse().setResponseCode(200).setBody(bundleV2)
                    }
                }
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
            // Seed v1.1.0 on disk so updating to v1.3.0 creates a rollback backup
            bundleStore.saveBundle("ext.newer", bundleV1)

            val manaKit = ManaKit(bundleStore = bundleStore)

            // fetchRepositories
            val repos = manaKit.fetchRepositories(listOf(repo1Url, repo2Url), forceRefresh = true)
            assertEquals(2, repos.size)

            val updates = manaKit.checkForUpdates(
                repoUrls = listOf(repo1Url, repo2Url),
                installed = listOf(
                    ManaInstalledExtension(id = "ext.newer", version = "1.1.0", hash = "old"),
                    ManaInstalledExtension(id = "ext.broken", version = "1.0.0"),
                    ManaInstalledExtension(id = "ext.major", version = "1.5.0"),
                    ManaInstalledExtension(id = "ext.hash", version = "1.0.0", hash = "old-hash"),
                ),
                forceRefresh = true,
            )

            assertEquals(4, updates.size)
            val newer = updates.first { it.manifest.id == "ext.newer" }
            assertEquals("1.3.0", newer.manifest.version)
            assertEquals(repo2Url, newer.repoUrl)
            assertFalse(newer.isBreakingChange)

            val major = updates.first { it.manifest.id == "ext.major" }
            assertTrue(major.isBreakingChange)

            val hashOnly = updates.first { it.manifest.id == "ext.hash" }
            assertEquals(ManaUpdateReason.HASH_CHANGED, hashOnly.reason)

            // HEAD metadata: 200 on server2, 405 graceful null fallback on server1
            val meta = manaKit.fetchBundleMetadata(newer)
            assertNotNull(meta)
            assertEquals("\"v2-etag\"", meta!!.eTag)
            val brokenUpdate = updates.first { it.manifest.id == "ext.broken" }
            assertNull(manaKit.fetchBundleMetadata(brokenUpdate))

            // maxBytes guard rejects oversized download
            var tooBigRejected = false
            try {
                manaKit.downloadUpdate(newer, maxBytes = 10)
            } catch (_: IOException) {
                tooBigRejected = true
            }
            assertTrue(tooBigRejected)

            // Reset attempt counter so retry test runs cleanly during batch update
            newerAttempts.set(0)
            var progressCalls = 0
            val batchResults = manaKit.updateExtensions(
                updates = listOf(newer, brokenUpdate, major),
                verifyHash = true,
                includeBreaking = false, // skips ext.major
                onProgress = { _, read, _ -> if (read > 0) progressCalls++ },
            )
            assertTrue(progressCalls > 0)
            assertEquals(2, batchResults.size) // ext.major skipped
            assertTrue(batchResults.first { it.update.manifest.id == "ext.newer" }.success)
            assertFalse(batchResults.first { it.update.manifest.id == "ext.broken" }.success)
            assertEquals(listOf("ext.newer"), manaKit.listInstalledBundles())

            // Verify loaded bundle is v1.3.0, then roll back to v1.1.0, then roll forward again
            manaKit.loadInstalledExtension("ext.newer", newer.manifest)!!.use { ext ->
                assertEquals("1.3.0", ext.getInfo().version)
            }
            assertTrue(manaKit.hasPreviousVersion("ext.newer"))
            assertTrue(manaKit.rollbackExtension("ext.newer"))
            manaKit.loadInstalledExtension("ext.newer", newer.manifest)!!.use { ext ->
                assertEquals("1.1.0", ext.getInfo().version)
            }
            assertTrue(manaKit.rollbackExtension("ext.newer"))
            manaKit.loadInstalledExtension("ext.newer", newer.manifest)!!.use { ext ->
                assertEquals("1.3.0", ext.getInfo().version)
            }

            assertTrue(manaKit.clearBundleCache() >= 1)
            assertTrue(manaKit.listInstalledBundles().isEmpty())
        } finally {
            server1.shutdown()
            server2.shutdown()
            tempDir.deleteRecursively()
        }
    }
}
