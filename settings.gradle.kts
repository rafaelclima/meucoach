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

rootProject.name = "MeuCoach"

include(":app")
include(":core:model")
include(":core:domain")
include(":core:coach-contract")
include(":core:data")
include(":core:designsystem")
