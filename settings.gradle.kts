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
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "Free Claude Code"

include(":app")
include(":fcc-updater")
include(":fcc-integrity")

// Keep OC's convention plugins and version catalog in their original build.
if (providers.gradleProperty("fccOpenCodeReview").orNull == "true") {
  includeBuild("opencode/native") {
    dependencySubstitution {
      substitute(module("com.example.fcc:opencode")).using(project(":androidApp"))
    }
  }
}
