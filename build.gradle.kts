plugins {
    id("maven-publish")
    id("net.neoforged.moddev")
    id("idea")
}

println("Release type: ${getReleaseType()}")

idea {
    module {
        isDownloadJavadoc = true
        isDownloadSources = true
    }
}


// ============
// Utilities
// ============

fun getReleaseType(): String {
    // If we"re doing a proper build
    if (System.getenv("BUILD_VERSION") != null) {
        val versionString = System.getenv("BUILD_VERSION").lowercase()

        if (versionString.contains("alpha")) {
            return "alpha"
        } else if (versionString.contains("beta")) {
            return "beta"
        }

        return "release"
    }

    return "dev"
}


// ============
// Standard commands (the same four in every port; see docs/testing.md, "Standard Gradle commands")
// ============

val fabricReleaseProjects = listOf(":enderio-fabric") // nests endercore-fabric
val neoForgeReleaseProjects = listOf(":enderio") // nests endercore and enderio-modded-conduits

// Headless server runs, in this order (each boots its own Minecraft server).
val headlessRunTasks = listOf(
    ":endercore-fabric:runGametest",
    ":enderio-fabric:runGametest",
    ":enderio-fabric:runCompatGametest",
    ":enderio-fabric:runCompatServer",
    ":enderio:runGameTestServer",
    ":enderio-modded-conduits:runGameTestServer",
    ":enderio:runCompatServer",
)

// The compat servers are dedicated servers and need an accepted EULA in their run folder (as on CI).
val acceptDevServerEula = tasks.register("acceptDevServerEula") {
    description = "Writes eula=true into the dev compat server run folders."
    val eulaFiles = listOf(
        layout.projectDirectory.file("enderio-fabric/runs/compatServer/eula.txt").asFile,
        layout.projectDirectory.file("enderio/run/compatServer/eula.txt").asFile,
    )
    outputs.files(eulaFiles)
    doLast {
        eulaFiles.forEach {
            it.parentFile.mkdirs()
            it.writeText("eula=true\n")
        }
    }
}

tasks.register("nonUiTest") {
    group = "standard"
    description = "Runs every test that needs no window: unit tests and checks of all projects, buildSrc tests, " +
        "Fabric and NeoForge server game tests and the compat launches. JUnit XML: */build/test-results/**."
    dependsOn(listOf(":endercore", ":enderio", ":enderio-modded-conduits", ":endercore-fabric", ":enderio-fabric")
        .map { "$it:check" })
    dependsOn(acceptDevServerEula)
    dependsOn(headlessRunTasks)
}

tasks.register("uiTest") {
    group = "standard"
    description = "Runs all Fabric client game tests (opens the game window; no real input, no mouse grab, no sound)."
    dependsOn(":endercore-fabric:runClientGametest", ":enderio-fabric:runClientGametest")
}

tasks.register<Sync>("buildFabric") {
    group = "standard"
    description = "Builds the Fabric release jar into build/dist/fabric."
    fabricReleaseProjects.forEach { path ->
        dependsOn("$path:jar")
        from(provider { project(path).tasks.named<Jar>("jar").get().archiveFile.get().asFile })
    }
    into(layout.buildDirectory.dir("dist/fabric"))
}

tasks.register<Sync>("buildForge") {
    group = "standard"
    description = "Builds the NeoForge release jars into build/dist/neoforge."
    neoForgeReleaseProjects.forEach { path ->
        dependsOn("$path:jar")
        from(provider { project(path).tasks.named<Jar>("jar").get().archiveFile.get().asFile })
    }
    into(layout.buildDirectory.dir("dist/neoforge"))
}

// Run order: the server runs one after another, after the checks; UI tests: endercore first.
gradle.projectsEvaluated {
    headlessRunTasks.zipWithNext().forEach { (before, after) ->
        tasks.findByPath(after)?.mustRunAfter(before)
    }
    headlessRunTasks.forEach { path -> tasks.findByPath(path)?.mustRunAfter(acceptDevServerEula) }
    tasks.findByPath(":enderio-fabric:runClientGametest")?.mustRunAfter(":endercore-fabric:runClientGametest")
}
