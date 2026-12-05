import org.gradle.jvm.tasks.Jar

dependencies {
    implementation(project(":common"))
    implementation(project(":api"))
    implementation("org.yaml:snakeyaml:2.2")
    compileOnly("com.velocitypowered:velocity-api:3.3.0-SNAPSHOT")
    annotationProcessor("com.velocitypowered:velocity-api:3.3.0-SNAPSHOT")

    // Same note as Paper: compileOnly means "don’t bundle"
    compileOnly("com.google.code.gson:gson:2.11.0")
}

tasks.named<Jar>("jar") {
    // Ensure :common compiles first
    dependsOn(project(":common").tasks.named("classes"))

    // Merge :common classes/resources into this jar
    from(project(":common").sourceSets.main.get().output)
    from(project(":api").sourceSets.main.get().output)

    archiveBaseName.set("eventbridge-velocity")

    // If you keep this, it applies only to the main jar task
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}




// Keep the packaged descriptor aligned with the release version.
tasks.processResources {
    inputs.property("pluginVersion", project.version.toString())
    filesMatching("velocity-plugin.json") {
        expand("pluginVersion" to project.version.toString())
    }
}
