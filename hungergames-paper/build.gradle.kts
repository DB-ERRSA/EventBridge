plugins {
    java
}

group = "com.eventbridge"
version = "1.0.0"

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