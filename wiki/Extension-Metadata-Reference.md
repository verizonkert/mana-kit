# Extension Metadata Reference

`ManaExtensionManifest` represents an entry in `sources.json`:

| Field | Type | Description |
| --- | --- | --- |
| `id` | `String` | Unique extension ID (e.g. `"anilist"`, `"komga"`) |
| `name` | `String` | Display name |
| `version` | `String` | Semver version |
| `description` | `String` | Short summary |
| `website` | `String?` | Upstream website URL |
| `rating` | `Int` | `0` = Safe, `1` = Mixed, `2` = Explicit/NSFW |
| `supportedLanguages` | `List<String>` | Language codes (e.g. `"en_US"`, `"UNIVERSAL"`) |
| `thumbnail` | `String?` | Filename under `<repoUrl>/assets/` |
| `developers` | `List<ManaDeveloper>` | Author list (`name`, `github`, `website`) |
| `path` | `String` | Bundle path under `<repoUrl>/sources/<path>.mana` |
| `environment` | `String` | `"source"` or `"tracker"` |
| `intents` | `Int` | 27-bit capability bitmask (`ManaIntent`) |
| `hash` | `String?` | Optional SHA-256 hash |
