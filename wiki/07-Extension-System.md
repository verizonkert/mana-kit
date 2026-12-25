# 07. Extension System

Mana extensions are divided into two environments:

- **`source`** (`environment == "source"`): Content & chapter sources (e.g., `Komga`).
- **`tracker`** (`environment == "tracker"`): Progress trackers (e.g., `AniList`).

## Intent Bitmask (`ManaIntent`)

`sources.json` includes an `intents: Int` 27-bit bitmask describing what capabilities an extension implements. Decode it with `manifest.decodedIntents` or `ManaIntent.decode(mask)`.

Key intents include:
- `PREFERENCE_MENU_BUILDER` (bit 0) — `getPreferenceMenu()`
- `PAGE_LINK_RESOLVER` (bit 3) — `getSectionsForPage()`, `resolvePageSection()`
- `AUTHENTICATABLE` (bit 5), `BASIC_AUTH` (bit 6), `OAUTH_AUTH` (bit 9)
- `PROVIDES_SEARCH` (bit 10), `PROVIDES_SEARCH_FORM` (bit 11), `PROVIDES_SEARCH_SORT_OPTIONS` (bit 12)
- `PROVIDES_CHAPTERS` (bit 21), `CHAPTERS_IN_CONTENT` (bit 20)
- `COVER_TRANSPORT` (bit 25), `PAGE_TRANSPORT` (bit 26)
