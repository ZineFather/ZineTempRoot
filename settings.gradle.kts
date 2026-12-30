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

rootProject.name = "ZineTempRoot"

include(
    ":app",
    ":core:model",
    ":core:device",
    ":core:compatibility",
    ":core:session",
    ":core:diagnostics",
    ":core:designsystem",
)
