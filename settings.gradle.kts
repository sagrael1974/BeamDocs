pluginManagement {
    includeBuild("build-logic")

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

rootProject.name = "BeamDocs"
include(":app")
include(":benchmark")
include(":core:artifact")
include(":core:common")
include(":core:navigation-contract")
include(":core:notifications")
include(":core:platform")
include(":core:privacy")
include(":core:scanner")
include(":core:security")
include(":core:settings")
include(":core:storage")
include(":core:ui")
include(":data:backup")
include(":data:documents")
include(":data:ocr")
include(":data:settings")
include(":data:signatures")
include(":domain:backup")
include(":domain:documents")
include(":domain:folders")
include(":domain:ocr")
include(":domain:signatures")
include(":feature:document")
include(":feature:backup")
include(":feature:folders")
include(":feature:home")
include(":feature:postscan")
include(":feature:scan")
include(":feature:settings")
include(":feature:signatures")
include(":test-utils:common")
include(":test-utils:android")
include(":ui:document-contract")
include(":ui:pdf-viewer")
include(":ui:signing-contract")
