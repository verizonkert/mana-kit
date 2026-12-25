# Installation Example

1. Add `:mana-kit` in `settings.gradle.kts`:
   ```kotlin
   include(":app", ":mana-kit")
   ```
2. Add the dependency in `app/build.gradle.kts`:
   ```kotlin
   dependencies {
       implementation(project(":mana-kit"))
   }
   ```
3. Ensure your project uses Kotlin `2.4.21` and JDK 17 (`compileSdk = 35`, `minSdk = 24`).
