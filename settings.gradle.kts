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
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "OmniShack"

include(":app")
include(":core:core-model")
include(":core:core-clock")
include(":core:core-cat")
include(":core:core-audio")
include(":core:core-dsp")
include(":core:core-logbook")
include(":core:core-awards")
include(":core:core-sync")
include(":core:core-ui")
include(":modes:mode-api")
include(":modes:mode-ft")
include(":modes:mode-voicekeyer")
include(":modes:mode-js8")
include(":modes:mode-hf-classic")
include(":modes:mode-sstv")
include(":modes:mode-packet-winlink")
include(":modes:mode-freedv")
include(":features:feature-help-offline")
include(":features:feature-qsl")
include(":features:feature-satellites")
include(":features:feature-portable")
