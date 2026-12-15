pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Google's copy of Maven Central: CI runners share IPs that repo.maven.apache.org rate-limits (429).
        maven { setUrl("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { setUrl("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        maven { setUrl("https://jitpack.io") }
    }
}

rootProject.name = "QuranHub"
include(":app")
include(":lib:prdownloader-service")
