pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "MicOn"

// domain/ is a complete Gradle build of its own (pure Kotlin, no Android).
// It is included here so that :app can use it. It can also be built alone
// with "gradlew -p domain test" on a machine that has no Android SDK.
includeBuild("domain")

include(":app")
