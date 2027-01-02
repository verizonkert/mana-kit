# mana-kit Maven Repository (`mvn-repo`)

This branch hosts the published Maven artifacts for **`com.github.verizonkert:mana-kit`** so Android projects can resolve it directly via Gradle or Apache Maven without Maven Central, JitPack, or a GitHub Packages token.

Artifacts are automatically published here by [`.github/workflows/publish.yml`](https://github.com/verizonkert/mana-kit/blob/main/.github/workflows/publish.yml) with `keep_files: true`, preserving previous versions alongside new releases.

## Usage

### Gradle (Kotlin DSL)

Add the repository to `settings.gradle.kts` (or `build.gradle.kts`):
``kotlin
dependencyResolutionManagement {
    repositories {
        maven { url = uri("https://raw.githubusercontent.com/verizonkert/mana-kit/mvn-repo/") }
    }
}
``

Add the dependency:
``kotlin
dependencies {
    implementation("com.github.verizonkert:mana-kit:0.4.0")
}
``

### Apache Maven (`pom.xml`)

``xml
<repositories>
    <repository>
        <id>mana-kit-mvn-repo</id>
        <url>https://raw.githubusercontent.com/verizonkert/mana-kit/mvn-repo/</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>com.github.verizonkert</groupId>
        <artifactId>mana-kit</artifactId>
        <version>0.4.0</version>
    </dependency>
</dependencies>
``

## Contents

- `com/github/verizonkert/mana-kit/<version>/` — `.aar`, `-sources.jar`, `.pom`, `.module`, and checksums (`.md5`, `.sha1`, `.sha256`, `.sha512`)
- `com/github/verizonkert/mana-kit/maven-metadata.xml` — Published version metadata

For source code and full documentation, see the [`main`](https://github.com/verizonkert/mana-kit/tree/main) branch and [Wiki](https://github.com/verizonkert/mana-kit/wiki).
