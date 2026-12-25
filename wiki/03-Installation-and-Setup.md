# 03. Installation & Setup

## Requirements

- **Android**: `minSdk = 24`, `compileSdk = 35`
- **Java / Kotlin**: JDK 17, Kotlin `2.4.21` (matching `quickjs-kt:1.1.3`)
- **Gradle**: 8.7+ / 9.x

## Gradle Setup

Include `:mana-kit` in `settings.gradle.kts` and depend on it from your app module:

```kotlin
dependencies {
    implementation(project(":mana-kit"))
}
```

Ensure `INTERNET` permission is present in your app's `AndroidManifest.xml` (already declared in `mana-kit`'s manifest).

## Unit Testing on JVM

For local JVM unit tests (`testDebugUnitTest`), include the desktop QuickJS JNI artifact:

```kotlin
testImplementation("io.github.dokar3:quickjs-kt-jvm:1.1.3")
```

## Building & Verifying

```bash
gradle :mana-kit:testDebugUnitTest :mana-kit:assembleRelease
```
