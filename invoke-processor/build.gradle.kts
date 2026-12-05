plugins {
    `java-library`
    alias(libs.plugins.vanniktech.publish)
    id("com.gradleup.shadow") version "9.6.1"
}

group = "dev.minestom-united.invoke"

repositories {
    mavenCentral()
    maven("https://eldonexus.de/repository/maven-public/")
}

dependencies {
    compileOnly("net.strokkur.japutil:code-gen:0.1.4")
    compileOnly("org.jetbrains:annotations:26.1.0")

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
    withSourcesJar()
}

tasks.shadowJar {
    configurations = listOf(project.configurations.compileClasspath.get())
    archiveClassifier = ""
    relocate("net.strokkur.japutil", "dev.minestomunited.invoke.shaded.japutil")
}

listOf(configurations.apiElements, configurations.runtimeElements).forEach {
    it.configure {
        outgoing.artifacts.clear()
        outgoing.artifact(tasks.shadowJar)
    }
}

tasks.test {
    useJUnitPlatform()
}
