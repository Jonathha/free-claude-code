pluginManagement {
  if (providers.gradleProperty("fccOpenCodeReview").orNull == "true") {
    resolutionStrategy.eachPlugin {
      if (requested.id.id in setOf("com.android.application", "com.android.library")) {
        useVersion("9.5.1")
      }
    }
  }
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
    if (providers.gradleProperty("fccOpenCodeReview").orNull == "true") {
      exclusiveContent {
        forRepository { maven { url = uri("https://jitpack.io") } }
        filter { includeGroup("com.github.termux.termux-app") }
      }
      exclusiveContent {
        forRepository {
          maven {
            url = settingsDir.resolve("opencode/native/third_party/maven").toURI()
            metadataSources { mavenPom(); artifact() }
          }
        }
        filter { includeGroup("com.k2fsa.sherpa.onnx") }
      }
    }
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
      substitute(module("io.github.kyant0:backdrop")).using(project(":third_party:backdrop"))
      substitute(module("com.example.fcc:opencode")).using(project(":androidApp"))
    }
  }
}
