pluginManagement {
    includeBuild("invoke-gradle-plugin")

    repositories {
        gradlePluginPortal()
        maven("https://eldonexus.de/repository/maven-public/")
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://eldonexus.de/repository/maven-public/")
    }
}

rootProject.name = "invoke"

include(
    ":invoke-runtime",
    ":invoke-processor",
    ":examples"
)