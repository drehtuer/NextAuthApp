pluginManagement {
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

// What each module may depend on is described in docs/architecture.adoc, "Building blocks".
include(":domain", ":vault", ":nextcloud", ":ui", ":app")
