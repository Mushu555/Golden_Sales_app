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

rootProject.name = "Golden-Sales-App"

// The Android app needs the Android SDK. On machines without it (servers, CI for the
// backend), run Gradle with -PbackendOnly to build just the services.
if (!providers.gradleProperty("backendOnly").isPresent) {
    include(":app")
}
include(":backend")
include(":customer-service")
include(":auth-service")
include(":sales-service")

