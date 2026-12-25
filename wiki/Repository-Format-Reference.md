# Repository Format Reference

A Mana repository serves `sources.json` at `<repoUrl>/sources.json`:

```json
{
  "repositoryName": "DangoBums Sources",
  "thumbnail": "https://dangobums.github.io/mana-extensions/main/assets/DangoBums.png",
  "sources": [
    {
      "id": "komga",
      "name": "Komga",
      "version": "1.0.4",
      "description": "Read and sync your own Komga server",
      "website": "https://komga.org",
      "rating": 1,
      "supportedLanguages": ["UNIVERSAL"],
      "thumbnail": "Komga.png",
      "developers": [{ "name": "dangobums", "github": "https://github.com/dangobums" }],
      "path": "Komga",
      "environment": "source",
      "intents": 115555577,
      "hash": "..."
    }
  ]
}
```

Bundle URLs resolve to `<repoUrl>/sources/<path>.mana`, and asset URLs resolve to `<repoUrl>/assets/<thumbnail>`.
