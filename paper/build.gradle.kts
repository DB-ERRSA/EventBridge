import org.gradle.jvm.tasks.Jar

dependencies {
    implementation(project(":common"))
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")

    // Keep compileOnly if you rely on the server-provided Gson (Paper/MC runtime usually has it).
    // If you need to bundle Gson yourself, tell me and I’ll switch you to Shadow properly.
    compileOnly("com.google.code.gson:gson:2.11.0")
}

tasks.named<Jar>("jar") {
    // Ensure :common compiles first
    dependsOn(project(":common").tasks.named("classes"))

    // Merge :common classes/resources into this jar
    from(project(":common").sourceSets.main.get().output)

    archiveBaseName.set("eventbridge-paper")
}



// Keep the packaged descriptor aligned with the release version.
tasks.processResources {
    inputs.property("pluginVersion", project.version.toString())
    filesMatching("plugin.yml") {
        expand("pluginVersion" to project.version.toString())
    }
}
