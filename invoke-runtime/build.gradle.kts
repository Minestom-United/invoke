plugins {
    `java-library`
    alias(libs.plugins.vanniktech.publish)
}

group = "dev.minestom-united"

repositories {
    mavenCentral()
}

dependencies {
    api("io.nats:jnats:2.27.0")
    api(libs.minestom.codec)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testAnnotationProcessor(project(":invoke-processor"))
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
    withSourcesJar()
}

tasks.test {
    useJUnitPlatform()
}

// Exercise custom client names here while the examples cover the default suffix.
tasks.compileTestJava {
    options.compilerArgs.add("-Ainvoke.clientSuffix=Stub")
}
