plugins {
    id("java-gradle-plugin")
    id("net.kyori.blossom") version "2.2.0"
    id("com.gradle.plugin-publish") version "2.2.1"
    id("com.gradleup.shadow") version "9.6.1"
}

group = "dev.minestom-united"
version = "0.0.3"

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
    withSourcesJar()
    withJavadocJar()
}

repositories {
    mavenCentral()
    maven("https://eldonexus.de/repository/maven-public/")
}

dependencies {
    implementation("net.strokkur.japutil:code-gen:0.1.4")
}

tasks.shadowJar {
    archiveClassifier = ""
    relocate("net.strokkur.japutil", "dev.minestomunited.invoke.plugin.shaded.japutil")
}

sourceSets {
    main {
        blossom {
            javaSources {
                property("version", project.version.toString())
            }
        }
    }
}

gradlePlugin {
    website = "https://github.com/Minestom-United/invoke"
    vcsUrl = "https://github.com/Minestom-United/invoke"
    plugins {
        create("invoke") {
            id = "dev.minestom-united.invoke"
            displayName = "Invoke codegen plugin"
            description = "Generates typed JSON-RPC clients for @InvokeService Java interfaces."
            tags.set(listOf("json-rpc", "codegen", "java"))
            implementationClass = "dev.minestomUnited.invoke.plugin.InvokePlugin"
        }
    }
}
