# Details & Reader Example

```kotlin
val content = source.getContent(contentId)
val chapters = source.getChapters(contentId)

val firstChapter = chapters.first()
val chapterData = source.getChapterData(contentId, firstChapter.chapterId)

for (page in chapterData.pages) {
    val url = page.url ?: continue
    // Uses getPageTransport if the source defines one, otherwise direct OkHttp
    val image = source.fetchPage(url)
    println("Loaded page ${image.status} (${image.bytes.size} bytes, ${image.contentType})")
}
```
