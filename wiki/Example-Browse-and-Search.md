# Browse & Search Example

```kotlin
// Fetch home sections
val sections = extension.getSectionsForPage("home")
for (section in sections) {
    val items = section.items ?: extension.resolvePageSection("home", section.id).items.orEmpty()
    println("${section.title}: ${items.size} items")
}

// Inspect search form and sort options
val searchForm = extension.getSearchForm()
val sortOptions = extension.getSortOptions()

// Perform a search
val page = extension.search(
    ManaSearchRequest(
        page = 1,
        query = "Berserk",
        sortOption = sortOptions.firstOrNull(),
    )
)
```
