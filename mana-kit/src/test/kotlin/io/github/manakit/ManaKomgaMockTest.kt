package io.github.manakit

import io.github.manakit.model.ManaSearchRequest
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertTrue
import org.junit.Test

class ManaKomgaMockTest {

    private val repoUrl = "https://dangobums.github.io/mana-extensions/main"

    @Test(timeout = 60_000)
    fun `exercises preference changes, chapters, pages, and image transports`() = runBlocking {
        val manaKit = ManaKit()
        val repo = manaKit.fetchRepository(repoUrl)

        // 1. Test AniList cover image fetch + preference change
        val anilistManifest = repo.sources.first { it.id == "anilist" }
        manaKit.loadExtension(repoUrl, anilistManifest).use { anilist ->
            val search = anilist.search(ManaSearchRequest(page = 1, query = "Berserk"))
            val coverUrl = search.results.firstOrNull()?.cover
            if (!coverUrl.isNullOrBlank()) {
                val img = anilist.fetchCover(coverUrl)
                assertTrue("Expected HTTP 200 for AniList cover", img.status == 200)
                assertTrue("Expected non-empty cover bytes", img.bytes.isNotEmpty())
            }
            anilist.triggerPreferenceChange("hideAdult", JsonPrimitive(true))
        }

        // 2. Test Komga preference change + chapters + chapter pages + image transports against MockWebServer
        val tinyPng = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        )
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath ?: ""
                return when {
                    path.endsWith("/thumbnail") || (path.contains("/pages/") && path.substringAfterLast("/").all { it.isDigit() }) -> {
                        MockResponse()
                            .setResponseCode(200)
                            .addHeader("Content-Type", "image/png")
                            .setBody(Buffer().write(tinyPng))
                    }
                    path.endsWith("/api/v1/users/me") ->
                        jsonResponse("""{"id":"u1","email":"test@example.com","roles":["USER"]}""")
                    path.endsWith("/api/v1/libraries") ->
                        jsonResponse("""[{"id":"lib1","name":"Manga"}]""")
                    path.endsWith("/api/v1/series/list") || path.endsWith("/api/v1/series") || path.endsWith("/api/v1/series/new") || path.endsWith("/api/v1/series/updated") ->
                        jsonResponse("""{"content":[{"id":"s1","libraryId":"lib1","name":"Test Series","booksCount":1,"booksReadCount":0,"booksUnreadCount":1,"booksInProgressCount":0,"metadata":{"status":"ONGOING","title":"Test Series","summary":"A summary","publisher":"","readingDirection":"LEFT_TO_RIGHT","genres":[],"tags":[]},"booksMetadata":{"authors":[],"tags":[]}}],"last":true,"totalElements":1,"totalPages":1}""")
                    path.endsWith("/api/v1/series/s1") ->
                        jsonResponse("""{"id":"s1","libraryId":"lib1","name":"Test Series","booksCount":1,"booksReadCount":0,"booksUnreadCount":1,"booksInProgressCount":0,"metadata":{"status":"ONGOING","title":"Test Series","summary":"A summary","publisher":"","readingDirection":"LEFT_TO_RIGHT","genres":[],"tags":[]},"booksMetadata":{"authors":[],"tags":[]}}""")
                    path.endsWith("/api/v1/series/s1/books") || path.endsWith("/api/v1/books/list") ->
                        jsonResponse("""{"content":[{"id":"b1","seriesId":"s1","seriesTitle":"Test Series","number":1,"name":"Ch 1","metadata":{"title":"Chapter 1","number":"1","numberSort":1,"releaseDate":"2024-01-01","authors":[]},"media":{"pagesCount":2,"status":"READY"},"created":"2024-01-01T00:00:00Z"}],"last":true,"totalElements":1,"totalPages":1}""")
                    path.endsWith("/api/v1/books/b1/pages") ->
                        jsonResponse("""[{"number":1,"mediaType":"image/png"},{"number":2,"mediaType":"image/png"}]""")
                    else ->
                        jsonResponse("""{"content":[],"last":true,"totalElements":0,"totalPages":0}""")
                }
            }
        }
        server.start()

        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val komgaManifest = repo.sources.first { it.id == "komga" }
            manaKit.loadExtension(repoUrl, komgaManifest).use { komga ->
                komga.triggerPreferenceChange("komga.server-url", JsonPrimitive(baseUrl))
                komga.triggerPreferenceChange("komga.api-key", JsonPrimitive("test-api-key"))

                val content = komga.getContent("s1")
                assertTrue(content.title == "Test Series")

                val chapters = komga.getChapters("s1")
                assertTrue(chapters.isNotEmpty())

                val chapterData = komga.getChapterData("s1", chapters.first().chapterId)
                assertTrue(chapterData.pages.size == 2)

                val pageUrl = chapterData.pages.first().url!!
                val pageImg = komga.fetchPage(pageUrl)
                assertTrue("Expected HTTP 200 for Komga page", pageImg.status == 200)
                assertTrue(pageImg.bytes.contentEquals(tinyPng))

                val cover = content.cover
                if (!cover.isNullOrBlank()) {
                    val coverImg = komga.fetchCover(cover)
                    assertTrue("Expected HTTP 200 for Komga cover", coverImg.status == 200)
                }
            }
        } finally {
            server.shutdown()
        }
    }

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .addHeader("Content-Type", "application/json")
            .setBody(body)
}
