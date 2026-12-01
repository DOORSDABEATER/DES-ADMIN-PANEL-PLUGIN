plugins {
    java
}

group = "com.dragonempire"
version = "1.0.4"

repositories {
    // Resolve Paper API metadata from Paper first; Maven Central can rate-limit
    // dynamic Paper build metadata requests during concurrent CI runs.
    maven("https://repo.papermc.io/repository/maven-public/")
    mavenCentral()
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.+")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}
