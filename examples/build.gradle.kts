plugins {
    java
    id("dev.minestom-united.invoke")
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":invoke-runtime"))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java.toolchain {
    languageVersion = JavaLanguageVersion.of(25)
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}
