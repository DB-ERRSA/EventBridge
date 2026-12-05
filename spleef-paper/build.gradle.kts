plugins {
    java
}

group = "com.eventbridge"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    implementation(project(":common"))
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

tasks.jar {
    dependsOn(":common:jar")

    from({
        project(":common")
            .tasks
            .named("jar")
            .get()
            .outputs
            .files
            .files
            .map { zipTree(it) }
    })
}

// Keep the packaged descriptor aligned with the release version.
tasks.processResources {
    inputs.property("pluginVersion", project.version.toString())
    filesMatching("plugin.yml") {
        expand("pluginVersion" to project.version.toString())
    }
}
