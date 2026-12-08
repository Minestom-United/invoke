plugins {
    `java-library`
    alias(libs.plugins.vanniktech.publish)
    id("com.gradleup.shadow") version "9.6.1"
}

group = "dev.minestom-united.invoke"

repositories {
    mavenCentral()
    maven("https://eldonexus.de/repository/maven-public/")
    mavenLocal()
}

dependencies {
    compileOnly("net.strokkur.japutil:code-gen:0.1.6-SNAPSHOT")
    compileOnly("net.strokkur.japutil:source-map:0.1.6-SNAPSHOT")
    compileOnly("org.jetbrains:annotations:26.1.0")
    compileOnly(libs.minestom.codec)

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
