# 09. Data Models & Types

All models are `@Serializable` Kotlin data classes in `io.github.manakit.model`:

- **Manifest Models** (`ManaManifest.kt`): `ManaRepositoryManifest`, `ManaExtensionManifest`, `ManaDeveloper`, `ManaCatalogRating`, `ManaIntent`.
- **Discovery & Search** (`ManaModels.kt`): `ManaPageSection`, `ManaHighlight`, `ManaBadge`, `ManaSearchRequest`, `ManaPagedSearchResult`, `ManaSortOption`, `ManaOption`.
- **Content & Reader** (`ManaModels.kt`): `ManaContent`, `ManaChapter`, `ManaChapterData`, `ManaChapterPage`, `ManaChapterDocument`, `ManaTag`, `ManaSourceContext`, `ManaDeepLinkContext`.
- **Trackers & Auth** (`ManaModels.kt`): `ManaTrackEntry`, `ManaTrackProgress`, `ManaTrackerStatusOption`, `ManaTrackProgressUpdate`, `ManaUser`, `ManaOAuthURL`.
- **Forms** (`ManaModels.kt`): `ManaForm`, `ManaFormValidationResult`.

Dynamic UI form sections/fields and `additionalInfo` sections are preserved as `JsonObject` so Android UI layers (Compose / Views) can inspect every field type without losing extension-specific properties.
