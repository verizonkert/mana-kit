package io.github.manakit

import io.github.manakit.extension.ManaExtension
import io.github.manakit.model.ManaIntent
import io.github.manakit.model.ManaSearchRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManaAllExtensionsContractTest {

    private val repoUrl = "https://dangobums.github.io/mana-extensions/main"

    private data class StepResult(
        val name: String,
        val status: String,
        val detail: String,
    )

    private suspend fun check(
        results: MutableList<StepResult>,
        name: String,
        block: suspend () -> String,
    ) {
        try {
            val detail = block()
            results += StepResult(name, "PASS", detail)
        } catch (t: Throwable) {
            results += StepResult(name, "FAIL", "${t::class.simpleName}: ${t.message?.lineSequence()?.firstOrNull()}")
        }
    }

    @Test(timeout = 60_000)
    fun `verify all extensions in dangobums mana-extensions`() = runBlocking {
        val manaKit = ManaKit()
        val repo = manaKit.fetchRepository(repoUrl)
        println("Repository: ${repo.repositoryName} (${repo.sources.size} extensions)")

        var totalPass = 0
        var totalFail = 0
        var totalSkip = 0

        for (manifest in repo.sources) {
            val results = mutableListOf<StepResult>()
            val intents = manifest.decodedIntents
            println("\n=== ${manifest.name} (${manifest.id} v${manifest.version}, env=${manifest.environment}) ===")

            manaKit.loadExtension(repoUrl, manifest).use { ext ->
                check(results, "getInfo") {
                    val info = ext.getInfo()
                    assertEquals(manifest.id, info.id)
                    "${info.id} v${info.version}"
                }

                if (ManaIntent.PROVIDES_SEARCH_FORM in intents) {
                    check(results, "getSearchForm") {
                        val form = ext.getSearchForm()
                        assertTrue(form.sections.isNotEmpty())
                        "${form.sections.size} sections"
                    }
                }

                if (ext.hasMethod("validateSearchForm")) {
                    check(results, "validateSearchForm") {
                        val res = ext.validateSearchForm()
                        assertTrue(res.valid)
                        "valid=${res.valid}"
                    }
                }

                if (ManaIntent.PROVIDES_SEARCH_SORT_OPTIONS in intents) {
                    check(results, "getSortOptions") {
                        val opts = ext.getSortOptions()
                        assertTrue(opts.isNotEmpty())
                        "${opts.size} options"
                    }
                }

                if (ManaIntent.PREFERENCE_MENU_BUILDER in intents) {
                    check(results, "getPreferenceMenu") {
                        val menu = ext.getPreferenceMenu()
                        assertTrue(menu.sections.isNotEmpty())
                        "${menu.sections.size} sections"
                    }
                }

                if (manifest.id == "anilist") {
                    verifyAniList(ext, results)
                } else if (manifest.id == "komga") {
                    verifyKomgaWithoutServer(ext, results)
                }
            }

            for (r in results) {
                println("  [${r.status}] ${r.name}: ${r.detail}")
                when (r.status) {
                    "PASS" -> totalPass++
                    "FAIL" -> totalFail++
                    "SKIP" -> totalSkip++
                }
            }
        }

        println("\nSummary: $totalPass passed, $totalFail failed, $totalSkip skipped across ${repo.sources.size} extensions")
        assertEquals("Expected 0 failures across extensions", 0, totalFail)
    }

    private suspend fun verifyAniList(ext: ManaExtension, results: MutableList<StepResult>) {
        check(results, "isTracker") {
            assertTrue(ext.isTracker())
            "true"
        }

        var firstSectionId: String? = null
        check(results, "getSectionsForPage(home)") {
            val sections = ext.getSectionsForPage("home")
            assertTrue(sections.isNotEmpty())
            firstSectionId = sections.first().id
            "${sections.size} sections (first=${firstSectionId})"
        }

        if (firstSectionId != null) {
            check(results, "resolvePageSection($firstSectionId)") {
                val resolved = ext.resolvePageSection("home", firstSectionId!!)
                assertTrue((resolved.items?.size ?: 0) > 0)
                "${resolved.items?.size} items"
            }
        }

        var firstContentId: String? = null
        check(results, "search(Berserk)") {
            val page = ext.search(ManaSearchRequest(page = 1, query = "Berserk"))
            assertTrue(page.results.isNotEmpty())
            firstContentId = page.results.first().id
            "${page.results.size} results (first=${page.results.first().title})"
        }

        if (firstContentId != null) {
            check(results, "getContent($firstContentId)") {
                val content = ext.getContent(firstContentId!!)
                assertTrue(content.title.isNotBlank())
                "\"${content.title}\""
            }
        }

        check(results, "getStatusOptions") {
            val statuses = ext.getStatusOptions()
            assertTrue(statuses.isNotEmpty())
            "${statuses.size} statuses"
        }

        check(results, "getOAuthRequestURL") {
            val oauth = ext.getOAuthRequestURL()
            assertNotNull(oauth)
            assertEquals("com.seyden.mana", oauth!!.callbackScheme)
            oauth.url
        }

        check(results, "getTrackEntry(signed out)") {
            val entry = ext.getTrackEntry(firstContentId ?: "30002")
            assertNull(entry)
            "null"
        }

        check(results, "getLibraryPageLinks(signed out)") {
            val links = ext.getLibraryPageLinks()
            assertTrue(links.isEmpty())
            "0 links"
        }

        check(results, "handleURL(anilist.co/manga/30002)") {
            val ctx = ext.handleURL("https://anilist.co/manga/30002")
            assertNotNull(ctx?.content?.id)
            "resolved id=${ctx?.content?.id}"
        }

        results += StepResult("signed-in tracker calls", "SKIP", "requires ANILIST_TOKEN")
    }

    private suspend fun verifyKomgaWithoutServer(ext: ManaExtension, results: MutableList<StepResult>) {
        check(results, "isTracker") {
            assertFalse(ext.isTracker())
            "false"
        }

        var firstSectionId: String? = null
        check(results, "getSectionsForPage(home)") {
            val sections = ext.getSectionsForPage("home")
            assertTrue(sections.isNotEmpty())
            firstSectionId = sections.first().id
            "${sections.size} sections (first=$firstSectionId)"
        }

        // Without a configured Komga server URL/credentials, resolving a section should fail cleanly with an explicit message
        if (firstSectionId != null) {
            check(results, "resolvePageSection($firstSectionId, no server)") {
                var threw = false
                var msg = ""
                try {
                    ext.resolvePageSection("home", firstSectionId!!)
                } catch (t: Throwable) {
                    threw = true
                    msg = t.message?.lineSequence()?.firstOrNull() ?: t::class.simpleName.orEmpty()
                }
                assertTrue("Expected error when server URL is unconfigured", threw)
                "clean error: $msg"
            }
        }

        results += StepResult(
            "Komga live server calls (search/getContent/getChapters/getChapterData)",
            "SKIP",
            "requires a user-hosted Komga server URL + API key or credentials",
        )
    }
}
