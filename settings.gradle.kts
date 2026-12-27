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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "StayLynf"

// Dual Android Applications (2 Play Store listings sharing core & feature modules)
include(":app-owner")
include(":app-tenant")

// Shared Core Modules
include(":core:common")
include(":core:model")
include(":core:designsystem")
include(":core:auth")
include(":core:database")
include(":core:network")
include(":core:sync")
include(":core:pdf")
