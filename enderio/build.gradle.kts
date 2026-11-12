import java.io.ByteArrayInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.*

plugins {
    id("mod-common-conventions")
}

println("Building Ender IO version ${project.version}")

// Client screenshot tests (see docs/testing.md)
val screenshotRunDir = project.file("run/screenshot-tests")
val screenshotOutputDir = project.layout.buildDirectory.dir("screenshots").get().asFile
val screenshotReferenceDir = project.file("src/screenshotTest/resources/references")
// -PupdateScreenshotReferences: overwrite the reference images with this run's screenshots
val updateScreenshotReferences = project.hasProperty("updateScreenshotReferences")
// -PscreenshotTests=machines,conduits: only run these scenarios
val screenshotTestFilter = (project.findProperty("screenshotTests") as String?) ?: ""


sourceSets {
    main {
        resources {
            srcDir("src/generated/resources")
        }
        java {
            // TODO(26.3): Integrations without 26.3 builds.
            listOf("laserio", "ftb_ultimine").forEach {
                exclude("com/enderio/enderio/compat/$it/**")
            }
            // TODO(26.3): Porting aid. `-PeioDatagenInMain` compiles the datagen sources together with main so datagen
            //  errors can be counted while main does not compile yet (see porting/tools/compile_datagen.sh).
            if (project.hasProperty("eioDatagenInMain")) {
                srcDir("src/datagen/java")
            }
        }
    }

    create("datagen") {
        compileClasspath += sourceSets.main.get().output
    }

    create("gametest") {
        compileClasspath += sourceSets.main.get().output
        //runtimeClasspath += configurations.getByName("gametestLocalRuntime")
    }

    // Screenshot checks (missing textures, reference images, log scan). Plain Java, no Minecraft or loader classes,
    // so they can be unit tested on their own and reused to verify the Fabric client run.
    val screenshotCheck = create("screenshotCheck")

    create("screenshotCheckTest") {
        compileClasspath += screenshotCheck.output
        runtimeClasspath += screenshotCheck.output
    }

    // Client screenshot test harness (test-only mod "enderio_screenshot_tests").
    create("screenshotTest") {
        compileClasspath += sourceSets.main.get().output + screenshotCheck.output
    }
}

configurations {
    val localRuntime by creating

    runtimeClasspath {
        extendsFrom(localRuntime)
    }

    testImplementation {
        extendsFrom(implementation.get())
    }

    testCompileOnly  {
        extendsFrom(compileOnly.get())
    }

    testRuntimeOnly  {
        // TODO: Mekanism breaks our unit tests...
        exclude(group = "mekanism", module = "Mekanism")
        extendsFrom(runtimeOnly.get())
    }

    testAnnotationProcessor  {
        extendsFrom(annotationProcessor.get())
    }

    val datagenImplementation by getting {
        extendsFrom(implementation.get())
    }
    val datagenCompileOnly by getting {
        extendsFrom(compileOnly.get())
    }
    val datagenRuntimeOnly by getting {
        extendsFrom(runtimeOnly.get())
    }
    val datagenAnnotationProcessor by getting {
        extendsFrom(annotationProcessor.get())
    }
    val gametestImplementation by getting {
        extendsFrom(implementation.get())
    }
    val gametestCompileOnly by getting {
        extendsFrom(compileOnly.get())
    }
    val gametestRuntimeOnly by getting {
        extendsFrom(runtimeOnly.get())
    }
    val gametestAnnotationProcessor by getting {
        extendsFrom(annotationProcessor.get())
    }
    val screenshotTestImplementation by getting {
        extendsFrom(implementation.get())
    }
    val screenshotTestCompileOnly by getting {
        extendsFrom(compileOnly.get())
    }
    val screenshotTestRuntimeOnly by getting {
        extendsFrom(runtimeOnly.get())
    }
}

// https://javadoc.io/doc/org.mockito/mockito-core/latest/org.mockito/org/mockito/Mockito.html#0.3
val mockitoAgent = configurations.create("mockitoAgent")

dependencies {
    val localRuntime by configurations.getting

    // EnderIO bundles EnderCore.
    api(project(":endercore"))
    jarJar(project(":endercore"))

    // Graphlib
    api(libs.graphlib)
    jarJar(libs.graphlib)

    // TODO(26.3): Third-party integrations are disabled until they publish 26.3 builds.
    //  Their source lives under com.enderio.enderio.compat and is excluded from compilation below.
    // Include built-in "addons". The addon only registers its AE2 conduits when AE2 is installed.
    // Non-transitive: keeps the addon's runtime-only AE2 (alpha) and GuideME off Ender IO's own runs, so they run the
    // addon without AE2. The addon's game test run (`:enderio-modded-conduits:runGameTestServer`) loads AE2.
    jarJar(project(":enderio-modded-conduits"))
    localRuntime(project(":enderio-modded-conduits")) {
        isTransitive = false
    }

    // // Almost Unified
    // compileOnly(variantOf(libs.almostUnified) {
    // classifier("api")
    // })

    // JEI
    compileOnly(libs.bundles.jeiApi)
    localRuntime(libs.bundles.jei)

    // CC: Tweaked
    compileOnly(libs.bundles.ccTweakedApi)
    localRuntime(libs.ccTweakedForge)

    // Jade
    compileOnly(libs.jade)
    localRuntime(libs.jade)

    // //Athena ctm
    // localRuntime(libs.athena)

    // // AE2
    // compileOnly(variantOf(libs.ae2) {
    // classifier("api")
    // })

    // localRuntime(libs.ae2)

    // // TODO: Re-add Enchantment descriptions if we add enchantments again

    // // Mekanism
    // compileOnly(variantOf(libs.mekanism) {
    // classifier("api")
    // })

    // localRuntime(libs.mekanism)

    // // Refined Storage
    // compileOnly(libs.refinedStorage)
    // localRuntime(libs.refinedStorage)

    // //Laserio
    // compileOnly(libs.laserio)
    // localRuntime(libs.laserio)


    // // FTB Ultimine Addon
    // compileOnly(libs.ftbUltimine)
    // localRuntime(libs.ftbUltimine)

    // Curios
    compileOnly(libs.curios)
    localRuntime(libs.curios)

    // // Sodium + Iris to test shader compatibility
    // compileOnly(libs.iris)
    // localRuntime(libs.sodium)
    // localRuntime(libs.iris)


    // Unit tests
    testImplementation(libs.junitJupiter)
    testRuntimeOnly(libs.junitPlatformLauncher)
    testImplementation(libs.neoforgeTestFramework)

    // Mocks
    testImplementation(libs.mockito)
    testImplementation(libs.mockitoJunit)
    mockitoAgent(libs.mockito) { isTransitive = false }

    // Setup gametests
    val gametestImplementation by configurations.getting
    gametestImplementation(libs.neoforgeTestFramework) {
        isTransitive = false
    }

    // The game test run loads the bundled addon too, without AE2 by default (the addon must not break Ender IO when
    // AE2 is missing). `-PgametestWithAe2` adds AE2 and GuideME to check the same tests with AE2 installed.
    val gametestRuntimeOnly by configurations.getting
    gametestRuntimeOnly(project(":enderio-modded-conduits")) {
        isTransitive = false
    }
    if (project.hasProperty("gametestWithAe2")) {
        gametestRuntimeOnly(libs.ae2)
        gametestRuntimeOnly(libs.guideme)
    }

    // Also allow running gametests in client+server but don't declare as a dependency
    localRuntime(libs.neoforgeTestFramework) {
        isTransitive = false
    }

    // Unit tests of the screenshot checks
    val screenshotCheckTestImplementation by configurations.getting
    val screenshotCheckTestRuntimeOnly by configurations.getting
    screenshotCheckTestImplementation(libs.junitJupiter)
    screenshotCheckTestRuntimeOnly(libs.junitPlatformLauncher)

    // The screenshot run loads JEI (the `jei` scenario drives it; its overlays are switched off for every other
    // scenario by the test plugin). Only JEI: Jade's HUD would change the world screenshots.
    val screenshotTestCompileOnly by configurations.getting
    val screenshotTestRuntimeOnly by configurations.getting
    screenshotTestCompileOnly(libs.jeiCommon)
    screenshotTestRuntimeOnly(libs.bundles.jei)
}

neoForge {
    enable {
        version = libs.versions.neoforge.get()
        isDisableRecompilation = System.getenv("CI") == "true"
    }

    accessTransformers {
        publish(project.file("src/main/resources/META-INF/accesstransformer.cfg"))
    }

    addModdingDependenciesTo(sourceSets.getByName("datagen"))
    addModdingDependenciesTo(sourceSets.getByName("gametest"))
    addModdingDependenciesTo(sourceSets.getByName("screenshotTest"))

    val modEnderio by mods.creating {
        sourceSet(sourceSets.getByName("datagen"))
        sourceSet(sourceSets.getByName("main"))
    }

    val modEnderioGametests by mods.creating {
        sourceSet(sourceSets.getByName("gametest"))
    }

    val modEnderioScreenshotTests by mods.creating {
        sourceSet(sourceSets.getByName("screenshotTest"))
        sourceSet(sourceSets.getByName("screenshotCheck"))
    }

    runs {
        configureEach {
            logLevel = org.slf4j.event.Level.INFO
        }

        // Client & Server runs contain default addons for ease.
        // Data + Game Test focus purely on the core mod.
        val client by creating {
            client()
            loadedMods = listOf(modEnderio)
        }

        val server by creating {
            server()
            loadedMods = listOf(modEnderio)

            gameDirectory = project.file("run/server")
        }

        // 26.x splits data generation into a client and a server run. Both write to the same folder and each run deletes
        // every file its own providers did not write (HashCache stale purge), so only one run may target it: clientData
        // fires GatherDataEvent.Client, and EnderIODataGen adds the server providers (tags, data maps, ...) to that event
        // too. Datapack registry entries (recipes, advancements, loot tables, conduits) come from
        // GatherDataRegistryEntriesEvent. Run with `./gradlew :enderio:runClientData`.
        val clientData by creating {
            clientData()
            loadedMods = listOf(modEnderio)
            programArguments.addAll(listOf(
                "--mod", "enderio",
                "--output", file("src/generated/resources").absolutePath,
                "--existing", file("src/main/resources").absolutePath,
                "--client",
            ))
        }

        val gameTestServer by creating {
            type = "gameTestServer"
            loadedMods = listOf(modEnderio, modEnderioGametests)
            sourceSet = sourceSets["gametest"]

            // Where the test framework's JUnitSummaryDumper writes its XML, for CI reporting.
            systemProperty("enderio.gametest.junit_dir", layout.buildDirectory.dir("test-results/gameTestServer").get().asFile.absolutePath)
        }

        // Useful for debugging tests, but will include the gametest datapack so I separated the run config.
        val gameTestClient by creating {
            client()
            loadedMods = listOf(modEnderio, modEnderioGametests)
        }

        // Boots the real client, builds a scene in a fresh superflat world, takes screenshots and exits.
        // `./gradlew :enderio:runClientScreenshotTests` (see docs/testing.md).
        val clientScreenshotTests by creating {
            client()
            loadedMods = listOf(modEnderio, modEnderioScreenshotTests)
            sourceSet = sourceSets["screenshotTest"]
            gameDirectory = screenshotRunDir

            systemProperty("enderio.screenshots.run", "true")
            systemProperty("enderio.screenshots.output", screenshotOutputDir.absolutePath)
            systemProperty("enderio.screenshots.references", screenshotReferenceDir.absolutePath)
            systemProperty("enderio.screenshots.update_references", updateScreenshotReferences.toString())
            systemProperty("enderio.screenshots.filter", screenshotTestFilter)
            // The checks use java.awt image classes only; never open an AWT window next to GLFW.
            systemProperty("java.awt.headless", "true")
            // Fixed window size so screenshots are comparable with the references.
            programArguments.addAll("--width", "854", "--height", "480")
        }
    }

    unitTest {
        enable()
        testedMod = modEnderio
        // Defaults to every mod in `mods`: keep the game test and screenshot test mods out of unit tests.
        loadedMods = listOf(modEnderio)
    }
}

// Expand variables in mods.toml
var generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    val replaceProperties = mapOf(
            "mod_version" to project.version,
            "minecraft_version_range" to libs.versions.minecraft.get(),
            "neoforge_version" to libs.versions.neoforge.get(),
            "loader_version_range" to "[4,)", // TODO
            "mekanism_version_range" to libs.versions.mekanismMod.get(),
            "ae2_version_range" to libs.versions.ae2.get(),
            "refinedstorage_version_range" to libs.versions.refinedStorage.get(),
            "ftb_ultimine_version_range" to libs.versions.ftbUltimine.get(),
			"curios_version_range" to libs.versions.curios.get()
    )

    inputs.properties(replaceProperties)
    into("build/generated/sources/modMetadata")

    from("src/main/templates") {
        filesMatching("META-INF/neoforge.mods.toml") {
            expand(replaceProperties)
        }
    }

    from("${rootDir}/docs/img/") {
        include("logo.png")
    }
}

// Add results to source set and to IDE sync
sourceSets.main.get().resources.srcDir(generateModMetadata)
neoForge.ideSyncTask(generateModMetadata)

tasks {
    test {
        jvmArgs("-javaagent:${mockitoAgent.asPath}")
        // ClientResourceCoverageTests reads the sources (to find the *Lang classes) and the generated en_us.json.
        systemProperty("enderio.projectDir", layout.projectDirectory.asFile.absolutePath)
        inputs.file(layout.projectDirectory.file("src/generated/resources/assets/enderio/lang/en_us.json"))
            .withPropertyName("enUsLang").withPathSensitivity(PathSensitivity.RELATIVE)
    }
}

tasks.named<CheckJarPackagesTask>("checkJarPackages") {
    // EnderCore and graphlib are nested jars (Jar-in-Jar), not classes, so only Ender IO's own package is allowed.
    allowedPackages.set(listOf("com.enderio.enderio"))
}

// region Shared sources guard (docs/fabric-port-plan.md, section 10.3)

// Like endercore's checkSharedSources: fails on NeoForge references in src/main/java (outside the NeoForge-only
// com.enderio.enderio.platform.neoforge) that the Fabric shim does not cover, and on shared code importing a NeoForge
// platform package, unless the reference is in shared-sources-baseline.txt (should stay empty). Fixed references
// only produce a "stale baseline entries" warning; remove them from the file.
val sharedSourcesBaseline = layout.projectDirectory.file("shared-sources-baseline.txt")

val checkSharedNeoForgeReferences = tasks.register<RewriteShimImportsTask>("checkSharedNeoForgeReferences") {
    group = "verification"
    description = "Fails if enderio shared code gains NeoForge references the Fabric shim does not cover."
    sourceDirs.from(layout.projectDirectory.dir("src/main/java"))
    toPrefix.set(ShimAllowList.SHIM_PREFIX)
    shimmed.set(ShimAllowList.SHIMMED)
    passthrough.set(ShimAllowList.PASSTHROUGH)
    excludedPackages.add("com.enderio.enderio.platform.neoforge")
    baselineFile.set(sharedSourcesBaseline)
    writeSources.set(false)
    outputDir.set(layout.buildDirectory.dir("tmp/checkSharedNeoForgeReferences"))
    reportFile.set(layout.buildDirectory.file("reports/checkSharedSources/neoforge.txt"))
}

val checkSharedLoaderImports = listOf("com.enderio.enderio.platform.neoforge", "com.enderio.core.platform.neoforge")
    .mapIndexed { index, prefix ->
        tasks.register<RewriteShimImportsTask>("checkSharedLoaderImports${index + 1}") {
            group = "verification"
            description = "Fails if enderio shared code imports $prefix."
            sourceDirs.from(layout.projectDirectory.dir("src/main/java"))
            fromPrefix.set(prefix)
            toPrefix.set(prefix)
            shimmed.set(emptyList())
            excludedPackages.add("com.enderio.enderio.platform.neoforge")
            baselineFile.set(sharedSourcesBaseline)
            writeSources.set(false)
            outputDir.set(layout.buildDirectory.dir("tmp/checkSharedLoaderImports${index + 1}"))
            reportFile.set(layout.buildDirectory.file("reports/checkSharedSources/loader-imports-${index + 1}.txt"))
        }
    }

val checkSharedSources = tasks.register("checkSharedSources") {
    group = "verification"
    description = "Checks that enderio shared code only uses shim-allow-listed NeoForge APIs and platform services."
    dependsOn(checkSharedNeoForgeReferences)
    dependsOn(checkSharedLoaderImports)
}

tasks.named("check") {
    dependsOn(checkSharedSources)
}

// endregion

// region Client source check

// Static checks for 26.x client pitfalls over endercore, enderio and the modded conduits (one task, they share GUI
// code and assets): GUI colours without alpha, texture/sprite/model identifiers that do not exist (vanilla ones
// against the Minecraft jar), blitSprite with texture paths and blit with sprite ids. See docs/testing.md.
val checkClientSources = tasks.register<CheckClientSourcesTask>("checkClientSources") {
    val projects = listOf(project(":endercore"), project, project(":enderio-modded-conduits"))
    projects.forEach { p ->
        sourceDirs.from(p.file("src/main/java"))
        resourceDirs.from(p.file("src/main/resources"), p.file("src/generated/resources"))
    }
    resourceJars.from(
        fileTree(layout.buildDirectory.dir("moddev/artifacts")) {
            include("minecraft-patched-*.jar")
            exclude("*-sources.jar", "*-merged.jar")
        },
    )
    dependsOn(tasks.matching { it.name == "createMinecraftArtifacts" })
    defaultNamespace.set("enderio")
    reportFile.set(layout.buildDirectory.file("reports/checkClientSources/report.txt"))
}

tasks.named("check") {
    dependsOn(checkClientSources)
}

// endregion

// region Screenshot tests

val screenshotCheckTest = tasks.register<Test>("screenshotCheckTest") {
    group = "verification"
    description = "Unit tests for the screenshot checks (plain Java, runs without Minecraft)."
    val sourceSet = sourceSets["screenshotCheckTest"]
    testClassesDirs = sourceSet.output.classesDirs
    classpath = sourceSet.runtimeClasspath
    useJUnitPlatform()
    systemProperty("java.awt.headless", "true")
}

tasks.named("check") {
    dependsOn(screenshotCheckTest)
    // Compile (not run) the game test and screenshot test sources, so API changes that break them fail `build`
    // instead of only the next game test or client run.
    dependsOn("compileGametestJava", "compileScreenshotTestJava")
}

val checkScreenshots = tasks.register<JavaExec>("checkScreenshots") {
    group = "verification"
    description = "Verifies the screenshots of the last client screenshot run (missing textures, references, game log)."
    classpath = sourceSets["screenshotCheck"].runtimeClasspath
    mainClass = "com.enderio.enderio.screenshottests.check.ScreenshotVerifier"
    systemProperty("java.awt.headless", "true")

    val verifierArgs = mutableListOf(
        "--screenshots", screenshotOutputDir.absolutePath,
        "--references", screenshotReferenceDir.absolutePath,
        "--require-run-result",
        "--log", File(screenshotRunDir, "logs/latest.log").absolutePath,
        "--junit", layout.buildDirectory.file("test-results/clientScreenshotTests/TEST-screenshots.xml").get().asFile.absolutePath,
    )
    if (updateScreenshotReferences) {
        verifierArgs += "--update-references"
    }
    args(verifierArgs)
}

tasks.matching { it.name == "runClientScreenshotTests" }.configureEach {
    val outputDir = screenshotOutputDir
    val runDir = screenshotRunDir
    doFirst {
        // Every run starts from scratch: no old screenshots, no old world.
        outputDir.deleteRecursively()
        File(runDir, "saves/enderio_screenshot_tests").deleteRecursively()
        runDir.mkdirs()
        // Fixed client options for comparable screenshots. The harness sets the important ones again at runtime;
        // this file mostly skips the first-launch screens.
        File(runDir, "options.txt").writeText(
            listOf(
                "onboardAccessibility:false",
                "skipMultiplayerWarning:true",
                "joinedFirstServer:true",
                "tutorialStep:none",
                "pauseOnLostFocus:false",
                "narrator:0",
                "fov:0.0",
                "guiScale:2",
                "renderDistance:6",
                "simulationDistance:6",
                "renderClouds:\"false\"",
                "bobView:false",
                "maxFps:60",
                "enableVsync:false",
                "fullscreen:false",
                "soundCategory_master:0.0",
                "soundCategory_music:0.0",
            ).joinToString("\n", postfix = "\n")
        )
    }
    finalizedBy(checkScreenshots)
}

// endregion

tasks.named<Jar>("jar") {
    // FIXME: Temporary - shipping datagen classes with build again for Endergy.
    from(sourceSets["datagen"].output)
}

tasks.withType<Jar> {
    manifest {
        attributes(mapOf(
                "Specification-Title" to "Ender IO",
                "Specification-Vendor" to "Team Ender IO",
                "Specification-Version" to "1",
                "Implementation-Title" to project.name,
                "Implementation-Version" to project.version,
                "Implementation-Vendor" to "Team Ender IO",
                "Implementation-Timestamp" to SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ").format(Date())
        ))
    }
}

tasks.register<Jar>("apiJar") {
    archiveClassifier.set("api")

    from(sourceSets["main"].output)
    from(sourceSets["main"].allJava)
    include("com/enderio/enderio/api/**")
}

tasks.register<Jar>("sourcesJar") {
    archiveClassifier.set("sources")
    from(sourceSets["main"].allJava)
}

tasks.build {
    dependsOn(tasks["apiJar"])
    dependsOn(tasks["sourcesJar"])
}

publishing {
    publications {
        create<MavenPublication>(project.name) {
            groupId = "com.enderio"
            artifactId = project.name
            version = "${project.version}"

            from(components["java"])
            artifact(tasks["apiJar"])
            artifact(tasks["sourcesJar"])

            pom {
                name.set("EnderIO")
                description.set("Ender IO")
                url.set("https://github.com/Team-EnderIO/EnderIO")

                licenses {
                    license {
                        name.set("Unlicense")
                        url.set("https://github.com/Team-EnderIO/EnderIO/blob/dev/1.21.1/LICENSE.txt")
                    }
                }

                scm {
                    url.set("https://github.com/Team-EnderIO/EnderIO.git")
                }
            }
        }
    }
}

// region Compat launch test (isolation rule 8, docs/fabric-port-plan.md section 12.2)

// A dedicated server with Ender IO (its usual dev runtime mods: JEI, Jade, CC: Tweaked, Curios, the modded conduits
// addon) plus popular 26.3 NeoForge mods that touch the same areas: AE2 (with GuideME; the ME conduit becomes
// active), Powah (energy, with Cloth Config), SecurityCraft (block and explosion hooks), mods that mixin into the
// same vanilla classes (Lithium, FerriteCore, Alternate Current, TerraBlender, GeckoLib) and multiloader layers
// (Architectury, Balm, Collective). Own source set and configuration: never a dependency of the
// published jar. Run `./gradlew :enderio:runCompatServer` (needs eula=true in run/compatServer/eula.txt); the server
// gets "stop" on its console, so it stops after its first tick; checkCompatServerLog then scans the log.
sourceSets {
    create("compat") {
        runtimeClasspath += sourceSets.main.get().output
    }
}

configurations {
    named("compatRuntimeOnly") {
        extendsFrom(configurations.implementation.get(), configurations.runtimeOnly.get(), configurations["localRuntime"])
    }
}

dependencies {
    val compatRuntimeOnly = configurations.getByName("compatRuntimeOnly")
    fun compat(notation: String) = compatRuntimeOnly(notation) { isTransitive = false }
    compatRuntimeOnly(libs.ae2) { isTransitive = false }
    compatRuntimeOnly(libs.guideme) { isTransitive = false }
    compat("maven.modrinth:powah:1vM3AToD") // 9.0.0-alpha-neoforge
    compat("maven.modrinth:cloth-config:26.3.159+neoforge")
    compat("maven.modrinth:security-craft:mgxwefx4") // v1.10.2.1-beta4
    compat("maven.modrinth:lithium:mc26.3-0.26.3-neoforge")
    compat("maven.modrinth:ferrite-core:9.0.0-neoforge")
    compat("maven.modrinth:alternate-current:neoforge-mc26.3-1.9.0")
    compat("maven.modrinth:architectury-api:22.0.5+neoforge")
    compat("maven.modrinth:balm:26.3.0.3+neoforge-26.3")
    // Not Puzzles Lib 26.3.17 (F9mIZLWF): its access transformer makes BlockEntity#type public, which NeoForge
    // 26.3.0.102's ReplaceFieldWithGetterAccess coremod rejects ("Field type in .../BlockEntity is not private"), so
    // the server crashes in Blocks.<clinit>, in Puzzles Lib's and NeoForge's code only. Fabric runs it.
    compat("maven.modrinth:collective:26.3.0-8.86-fabric+forge+neo")
    compat("maven.modrinth:geckolib:2s1O42FX") // 5.5.7 (NeoForge)
    compat("maven.modrinth:terrablender:Vmc9zVfq") // 26.3.0.0.9 (NeoForge)
}

val compatServerDir = project.file("run/compatServer")

neoForge {
    addModdingDependenciesTo(sourceSets.getByName("compat"))

    runs {
        create("compatServer") {
            server()
            loadedMods = listOf(mods.getByName("modEnderio"))
            sourceSet = sourceSets["compat"]
            gameDirectory = compatServerDir
            programArguments.add("--nogui")
        }
    }
}

val checkCompatServerLog = tasks.register<CheckLaunchLogTask>("checkCompatServerLog") {
    logFile.set(File(compatServerDir, "logs/latest.log"))
    ownIds.set(listOf("enderio", "endercore", "enderio_modded_conduits", "com.enderio", "enderio.mixins.json",
        "enderio.neoforge.mixins.json", "endercore.mixins.json"))
    startedMarker.set("For help, type \"help\"")
    reportFile.set(layout.buildDirectory.file("reports/compatServer/report.txt"))
}

tasks.matching { it.name == "runCompatServer" }.configureEach {
    val worldDir = File(compatServerDir, "world")
    val latestLog = File(compatServerDir, "logs/latest.log")
    doFirst {
        worldDir.deleteRecursively()
        latestLog.delete()
        // "stop" on the console once the server has logged "Done": the console thread builds the command source when
        // it reads a line, so a line read before the levels exist fails with a NullPointerException. Set at execution
        // time (the configuration cache cannot store a stream). Gives up after 5 minutes (the log check then fails).
        (this as JavaExec).standardInput = object : InputStream() {
            private var data: ByteArrayInputStream? = null
            override fun read(): Int {
                if (data == null) {
                    val deadline = System.currentTimeMillis() + 300_000
                    while (System.currentTimeMillis() < deadline
                        && !(latestLog.isFile && latestLog.readText().contains("For help, type \"help\""))) {
                        Thread.sleep(1000)
                    }
                    data = ByteArrayInputStream("stop\n".toByteArray())
                }
                return data!!.read()
            }
        }
    }
    finalizedBy(checkCompatServerLog)
}

// endregion
