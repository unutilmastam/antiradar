pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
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

rootProject.name = "ogoh"

// Module list: docs/01-architecture.md §2.2
include(":app")
include(":core:model")
include(":core:designsystem")
include(":core:database")
include(":core:network")
include(":core:datastore")
include(":core:location")
include(":core:audio")
include(":engine:alert")
include(":engine:brake")
include(":data:cameras")
include(":data:reports")
include(":hw:laser")
include(":service:drive")
include(":feature:drive")
include(":feature:map")
include(":feature:report")
include(":feature:settings")
include(":feature:module")
include(":feature:onboarding")
include(":tools:detekt-rules")
