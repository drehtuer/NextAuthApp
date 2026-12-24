pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "NextAuth"

// What each module may depend on is described in docs/architecture.adoc, "Building blocks". The check for it is in build-logic.
include(":domain", ":vault", ":nextcloud", ":ui", ":app")
