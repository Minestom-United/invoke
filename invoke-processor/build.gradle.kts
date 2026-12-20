plugins {
    `java-library`
    alias(libs.plugins.publish)
    alias(libs.plugins.shadow)
}

group = "dev.minestom-united"

repositories {
    mavenCentral()
    maven("https://eldonexus.de/repository/maven-public/")
}

dependencies {
    compileOnly(libs.codeGen)
    compileOnly(libs.sourceMap)
    compileOnly(libs.jetbrainsAnnotations)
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
