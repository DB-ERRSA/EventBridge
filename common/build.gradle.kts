plugins {
    id("java-library")
}

import org.gradle.api.tasks.compile.JavaCompile

        java {
            toolchain {
                languageVersion.set(JavaLanguageVersion.of(21))
            }
        }

dependencies {
    api("com.google.code.gson:gson:2.11.0")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}
