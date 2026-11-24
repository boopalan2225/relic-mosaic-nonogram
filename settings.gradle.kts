pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Maven Central, by its canonical CDN host rather than `mavenCentral()`.
        //
        // `mavenCentral()` dials repo.maven.apache.org, which does not resolve
        // on every network this project gets built on. The failure mode is the
        // reason this is spelled out: a DNS error surfaces as "plugin not found
        // in any of the following sources", which reads like a wrong version
        // number and costs an hour. repo1.maven.org is the same index -- the
        // host repo.maven.apache.org is a CNAME for it -- so this changes the
        // spelling, not the trust. Still HTTPS, still the same signed artifacts.
        //
        // Repeated below because Gradle compiles `pluginManagement` in
        // isolation from the rest of this file: a shared helper is not visible
        // here, and indirection would cost more than three duplicated lines.
        maven {
            name = "MavenCentral"
            url = uri("https://repo1.maven.org/maven2/")
        }
        // Last, and reachable for exactly one plugin: the foojay toolchain
        // resolver is published to the portal alone. Everything else resolves
        // above, so a normal build never dials it.
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // See the note in `pluginManagement` above.
        maven {
            name = "MavenCentral"
            url = uri("https://repo1.maven.org/maven2/")
        }
    }
}

rootProject.name = "Relic Mosaic Nonograms"
include(":app")
