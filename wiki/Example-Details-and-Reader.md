# Details & Reader Example

```kotlin
val content = source.getContent(contentId)
val chapters = content.chapters ?: source.getChapters(contentId)

val firstChapter = chapters.first()
val chapterData = source.getChapterData(contentId, firstChapter.chapterId)

val doc = chapterData.document
if (doc != null) {
    // EPUB, PDF, or HTML/text novel chapter
    println("Document: ${doc.contentType} (${doc.decodeBytes().size} bytes)")
} else {
    // Manga / comic image pages
    for (page in chapterData.pages) {
        val url = page.url ?: continue
        val image = source.fetchPage(url)
        println("Loaded page ${image.status} (${image.bytes.size} bytes, ${image.contentType})")
    }
}
```
