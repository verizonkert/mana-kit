# 08. Source & Tracker API

`ManaExtension` provides a unified `suspend` API for both sources and trackers:

## Discovery & Search
- `getSectionsForPage(pageId = "home")`
- `resolvePageSection(pageId = "home", sectionId)`
- `getSearchForm()`, `getSortOptions()`, `validateSearchForm(filters)`
- `search(ManaSearchRequest(...))`

## Content & Chapters
- `getContent(contentId, context = null)`
- `getChapters(contentId)`
- `getChapterData(contentId, chapterId)`
- `handleURL(url)`
- `fetchCover(url)` / `fetchPage(url)`

## Preferences & Auth
- `getPreferenceMenu()`
- `triggerPreferenceChange(fieldId, value)` / `triggerPreferenceAction(buttonId)`
- `getAuthenticatedUser()`, `handleBasicAuth(...)`, `getOAuthRequestURL()`, `handleOAuthCallback(...)`, `handleUserSignOut()`

## Trackers
- `getStatusOptions()`, `getTrackEntry(contentId)`
- `didUpdateStatus(contentId, status)`, `didUpdateLastReadChapter(contentId, chapter, volume)`
- `getEntryForm(contentId)`, `didSubmitEntryForm(contentId, form)`
- `removeTracking(contentId)`, `getLibraryPageLinks()`
