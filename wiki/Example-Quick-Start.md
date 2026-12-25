# Quick Start

```kotlin
import io.github.manakit.ManaKit
import io.github.manakit.model.ManaSearchRequest

suspend fun run() {
    val manaKit = ManaKit()
    val repoUrl = "https://dangobums.github.io/mana-extensions/main"

    val repo = manaKit.fetchRepository(repoUrl)
    val anilistManifest = repo.sources.first { it.id == "anilist" }

    manaKit.loadExtension(repoUrl, anilistManifest).use { anilist ->
        val results = anilist.search(ManaSearchRequest(page = 1, query = "Berserk"))
        println("Found ${results.results.size} titles")

        val first = results.results.first()
        val content = anilist.getContent(first.id)
        println("${content.title}: ${content.summary}")
    }
}
```
