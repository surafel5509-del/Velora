pluginManagement {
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

rootProject.name = "Velora"

include(
    ":app",
    ":core:designsystem",
    ":core:common",
    ":core:domain",
    ":core:data",
    ":core:network",
    ":core:player",
    ":feature:splash",
    ":feature:auth",
    ":feature:profiles",
    ":feature:home",
    ":feature:search",
    ":feature:details",
    ":feature:player",
    ":feature:mylist",
    ":feature:downloads",
    ":feature:notifications",
    ":feature:settings",
)
