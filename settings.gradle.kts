pluginManagement {
    includeBuild("invoke-gradle-plugin")

    repositories {
        gradlePluginPortal()
    }
}

rootProject.name = "invoke"

include(
    ":invoke-runtime",
    ":invoke-processor",
    ":examples"
)