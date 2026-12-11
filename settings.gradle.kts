pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
    maven("https://jitpack.io")
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
    maven("https://jitpack.io")
    maven("https://raw.githubusercontent.com/bravepipeproject/maven-repo/master/repository")
  }
}

rootProject.name = "OrbiTune"

include(":app")
include(":ktorExt")
include(":kotlinYtmusicScraper")
include(":modul-lirik")
include(":modul-unduh")
