plugins {
    id("java-library")
    id("maven-publish")
}

tasks.jar { archiveBaseName.set("eventbridge-api") }

publishing {
    publications {
        create<MavenPublication>("eventbridgeApi") {
            from(components["java"])
            artifactId = "eventbridge-api"
            pom {
                name.set("EventBridge API")
                description.set("Binary-only API for standalone ERRSA EventBridge add-ons")
            }
        }
    }
    repositories {
        maven {
            name = "AddonPackages"
            url = uri("https://maven.pkg.github.com/db-errsa/eventbridge-addons")
            credentials {
                username = System.getenv("EVENTBRIDGE_PUBLISH_USER") ?: ""
                password = System.getenv("EVENTBRIDGE_PUBLISH_TOKEN") ?: ""
            }
        }
    }
}
