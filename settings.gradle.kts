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

rootProject.name = "sams-android-security-platform"

include(":shared:core", ":shared:catalogue", ":shared:store")
include(":android:app", ":android:privilege", ":android:executors")
