pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { mavenCentral() }
}

rootProject.name = "orbithash"

include(
    ":libs:shared-kernel",
    ":libs:physics",
    ":libs:contracts",
    ":services:coordinator:domain",
    ":services:coordinator:application",
    ":services:coordinator:infrastructure",
    ":services:worker:application",
    ":services:worker:infrastructure",
    ":services:scenario-service:domain",
    ":services:scenario-service:application",
    ":services:scenario-service:infrastructure",
    ":services:event-detector:domain",
    ":services:event-detector:application",
    ":services:event-detector:infrastructure",
    ":services:gateway:application",
    ":services:gateway:infrastructure",
)
