package io.github.manakit

import io.github.manakit.model.ManaIntent
import io.github.manakit.model.ManaSearchRequest
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ManaBooksRepoTest {

    private val repoUrl = "https://mana-core.github.io/Books"

    @Test(timeout = 300_000)
    fun `load and probe all extensions in mana-core Books`() = runBlocking {
        val fastClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
        val manaKit = ManaKit(httpClient = fastClient)
        val repo = manaKit.fetchRepository(repoUrl)
        println("Repository: ${repo.repositoryName} (${repo.sources.size} extensions)")
        assertTrue(repo.sources.isNotEmpty())

        var loadedCount = 0
        var failedLoadCount = 0

        for (manifest in repo.sources) {
            val intents = manifest.decodedIntents
            println("\n=== ${manifest.name} (${manifest.id} v${manifest.version}, intents=${manifest.intents}) ===")
            try {
                manaKit.loadExtension(repoUrl, manifest).use { ext ->
                    loadedCount++
                    val info = ext.getInfo()
                    println("  [LOAD] OK: ${info.id} v${info.version} (chaptersInContent=${ManaIntent.CHAPTERS_IN_CONTENT in intents}, providesChapters=${ManaIntent.PROVIDES_CHAPTERS in intents})")

                    if (ManaIntent.PREFERENCE_MENU_BUILDER in intents) {
                        runStep("getPreferenceMenu") {
                            val menu = ext.getPreferenceMenu()
                            "${menu.sections.size} sections"
                        }
                    }

                    if (ManaIntent.PROVIDES_SEARCH_FORM in intents) {
                        runStep("getSearchForm") {
                            val form = ext.getSearchForm()
                            "${form.sections.size} sections"
                        }
                    }

                    if (ManaIntent.PROVIDES_SEARCH_SORT_OPTIONS in intents) {
                        runStep("getSortOptions") {
                            val opts = ext.getSortOptions()
                            "${opts.size} options"
                        }
                    }

                    if (ManaIntent.PAGE_LINK_RESOLVER in intents) {
                        runStep("getSectionsForPage") {
                            val sections = ext.getSectionsForPage("home")
                            "sections=${sections.size} (${sections.firstOrNull()?.id})"
                        }
                    }

                    if (ManaIntent.PROVIDES_SEARCH in intents) {
                        var firstId: String? = null
                        runStep("search('love')") {
                            val res = ext.search(ManaSearchRequest(page = 1, query = "love"))
                            firstId = res.results.firstOrNull()?.id
                            "${res.results.size} results (first=$firstId)"
                        }
                        if (firstId != null) {
                            var firstChapterId: String? = null
                            runStep("getContent($firstId)") {
                                val content = ext.getContent(firstId!!)
                                firstChapterId = content.chapters?.firstOrNull()?.chapterId
                                "title=${content.title}, chapters=${content.chapters?.size}"
                            }
                            if (ManaIntent.CHAPTERS_IN_CONTENT !in intents && ext.hasMethod("getChapters")) {
                                runStep("getChapters($firstId)") {
                                    val chs = ext.getChapters(firstId!!)
                                    if (firstChapterId == null) firstChapterId = chs.firstOrNull()?.chapterId
                                    "${chs.size} chapters"
                                }
                            }
                            if (firstChapterId != null && ext.hasMethod("getChapterData")) {
                                runStep("getChapterData($firstChapterId)") {
                                    val data = ext.getChapterData(firstId!!, firstChapterId!!)
                                    val doc = data.document
                                    if (doc != null) {
                                        "document(status=${doc.status}, ct=${doc.contentType}, bytes=${doc.decodeBytes().size})"
                                    } else {
                                        "pages=${data.pages.size}"
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                failedLoadCount++
                println("  [LOAD] FAIL: ${t::class.simpleName}: ${t.message}")
            }
        }

        println("\nSummary: $loadedCount loaded, $failedLoadCount failed to load out of ${repo.sources.size}")
    }

    private suspend fun runStep(name: String, block: suspend () -> String) {
        try {
            val detail = block()
            println("  [PASS] $name: $detail")
        } catch (t: Throwable) {
            println("  [FAIL] $name: ${t::class.simpleName}: ${t.message?.lineSequence()?.firstOrNull()}")
        }
    }
}
