// Lets this service build on its own (cd customer-service && ./gradlew test).
// The repository root build ignores this file and uses ../settings.gradle.kts.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "customer-service"
