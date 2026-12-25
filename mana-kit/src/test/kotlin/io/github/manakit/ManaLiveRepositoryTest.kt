package io.github.manakit

import io.github.manakit.model.ManaSearchRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManaLiveRepositoryTest {

    private val repoUrl = "https://dangobums.github.io/mana-extensions/main"

    @Test(timeout = 60_000)
    fun `reads dangobums mana-extensions repository and runs AniList and Komga bundles`() = runBlocking {
        val manaKit = ManaKit(logger = { lvl, msg -> println("[JS $lvl] $msg") })
        println("1. Fetching repository...")
        val repo = manaKit.fetchRepository(repoUrl)
        println("2. Fetched ${repo.sources.size} sources")

        assertEquals("DangoBums Sources", repo.repositoryName)
        assertTrue(repo.sources.any { it.id == "anilist" && it.isTracker })
        assertTrue(repo.sources.any { it.id == "komga" && !it.isTracker })

        val anilistManifest = repo.sources.first { it.id == "anilist" }
        println("3. Loading AniList bundle...")
        manaKit.loadExtension(repoUrl, anilistManifest).use { anilist ->
            println("4. getInfo...")
            val info = anilist.getInfo()
            assertEquals("anilist", info.id)
            assertTrue(anilist.isTracker())

            println("5. getSearchForm...")
            val searchForm = anilist.getSearchForm()
            assertTrue(searchForm.sections.isNotEmpty())

            println("6. getSortOptions...")
            val sortOptions = anilist.getSortOptions()
            assertTrue(sortOptions.isNotEmpty())

            println("7. validateSearchForm...")
            val validation = anilist.validateSearchForm()
            assertTrue(validation.valid)

            println("8. getPreferenceMenu...")
            val prefMenu = anilist.getPreferenceMenu()
            assertTrue(prefMenu.sections.isNotEmpty())

            println("9. getStatusOptions...")
            val statuses = anilist.getStatusOptions()
            assertTrue(statuses.isNotEmpty())

            println("10. getOAuthRequestURL...")
            val oauth = anilist.getOAuthRequestURL()
            assertNotNull(oauth)
            assertEquals("com.seyden.mana", oauth!!.callbackScheme)

            println("11. getTrackEntry...")
            // Signed-out tracker must return null
            assertNull(anilist.getTrackEntry("30002"))

            println("12. search...")
            // Live search against AniList GraphQL API
            val searchResult = anilist.search(ManaSearchRequest(page = 1, query = "Berserk"))
            assertTrue(searchResult.results.isNotEmpty())
            assertFalse(searchResult.results.first().id.isBlank())

            println("13. getContent...")
            // Live getContent against AniList GraphQL API
            val content = anilist.getContent(searchResult.results.first().id)
            assertTrue(content.title.isNotBlank())
        }

        val komgaManifest = repo.sources.first { it.id == "komga" }
        println("14. Loading Komga bundle...")
        manaKit.loadExtension(repoUrl, komgaManifest).use { komga ->
            val info = komga.getInfo()
            assertEquals("komga", info.id)
            assertFalse(komga.isTracker())

            val searchForm = komga.getSearchForm()
            assertTrue(searchForm.sections.isNotEmpty())

            val prefMenu = komga.getPreferenceMenu()
            assertTrue(prefMenu.sections.isNotEmpty())
        }
        println("15. Done!")
    }
}
