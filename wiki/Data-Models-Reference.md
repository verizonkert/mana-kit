# Data Models Reference

All data models reside in `io.github.manakit.model`:

## Content & Reader Models
- `ManaSourceInfo(id, name, version, description, website, rating, supportedLanguages, thumbnail, developers)`
- `ManaPageSection(id, title, subtitle, style, hasMore, items)`
- `ManaHighlight(id, title, cover, subtitle, badge, link, contentRating, entry)`
- `ManaSearchRequest(page, query, listId, sortOption, sortAscending, filters)`
- `ManaPagedSearchResult(results, isLastPage)`
- `ManaContent(title, cover, contentRating, webUrl, status, summary, tags, contentType, recommendedPanelMode, additionalInfo, trackerInfo, chapters)`
- `ManaChapter(chapterId, number, index, date, language, title, volume, scanlator, webUrl)`
- `ManaChapterData(pages, document)` / `ManaChapterPage(url, raw, index)` / `ManaChapterDocument(status, url, contentType, base64)`

## Tracker & Auth Models
- `ManaTrackerStatusOption(id, title, isDefault)`
- `ManaTrackEntry(status, progress: ManaTrackProgress)`
- `ManaTrackProgress(lastReadChapter, maxAvailableChapter, lastReadVolume)`
- `ManaUser(handle, displayName, avatar)`
- `ManaOAuthURL(url, callbackScheme, params)`
- `ManaForm(sections)` / `ManaFormValidationResult(valid, message)`
