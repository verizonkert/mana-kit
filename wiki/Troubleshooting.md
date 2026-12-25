# Troubleshooting

## `UnsatisfiedLinkError` in JVM Unit Tests
Make sure `testImplementation("io.github.dokar3:quickjs-kt-jvm:1.1.3")` is included in `build.gradle.kts` so desktop JNI binaries are available during `testDebugUnitTest`.

## `Set your Komga server address in this source's settings.`
Ensure you pass the namespaced preference IDs returned by `getPreferenceMenu()` (for Komga: `"komga.server-url"` and `"komga.api-key"`).

## Kotlin Metadata Version Mismatch
`quickjs-kt:1.1.3` targets Kotlin `2.4.x`. Ensure your project uses Kotlin `2.4.21` (configured in `gradle/libs.versions.toml`).
