// Ender IO for Fabric (docs/fabric-port-plan.md, hybrid approach; section 12).
//
// Built like endercore-fabric: the shared enderio sources are not moved. This project copies enderio/src/main/java
// (minus the NeoForge platform code, the client packages and the third-party integrations for now), rewrites the
// allow-listed NeoForge imports to endercore's shim package (com.enderio.core.shim.neoforged, isolation rule 1), the
// not yet decoupled ones to enderio's own compile stubs (com.enderio.enderio.shim.neoforged) and GraphLib to its
// relocated copy, and compiles them together with:
//   src/stubs/java  temporary Fabric stand-ins: NeoForge types the decoupling has not removed yet, and the excluded
//                   client/compat classes shared code still names (each listed in the plan, section 12)
//   src/main/java   the Fabric glue (com.enderio.enderio.platform.fabric): entry point, loot, lookups, mixins
// The NeoForge build (:enderio) is unaffected.

import java.util.zip.ZipFile

plugins {
    `java-library`
    id("net.fabricmc.fabric-loom")
}

group = "com.enderio"
base.archivesName = "enderio-fabric"

// Same (git-derived) version as the NeoForge enderio jar.
evaluationDependsOn(":enderio")
version = project(":enderio").version

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "10000"))
}

val minecraftVersion = "26.3"
val sharedProjectDir = rootProject.layout.projectDirectory.dir("enderio")

// region Shared sources


// Packages left out for now (plan section 12). The integrations get Fabric builds in phase 10. compat.vanilla (spawn eggs) is not an integration and stays.
val excludedSharedPackages = listOf(
    "com.enderio.enderio.platform.neoforge",
    "com.enderio.enderio.compat.almostunified",
    "com.enderio.enderio.compat.cctweaked",
    "com.enderio.enderio.compat.curios",
    "com.enderio.enderio.compat.ftb_ultimine",
    "com.enderio.enderio.compat.jade",
    "com.enderio.enderio.compat.jei",
    "com.enderio.enderio.compat.laserio",
)

val sharedJavaDir = sharedProjectDir.dir("src/main/java")

// Single shared files left out (each needs a reason; remove an entry once the file compiles on Fabric).
val excludedSharedFiles = listOf<String>(
)

// Source patches applied to the copy before the rewrite: regex (literal text through lit()) and replacement per file,
// applied to the whole file; each must match at least once in the shared original, so the build fails as soon as the
// shared code changes (then update or delete the entry). Empty: every NeoForge extension call in shared server code
// now goes through com.enderio.enderio.platform.EnderIOServices.EXTENSIONS (NeoForge: the same call; Fabric:
// platform.fabric.FabricExtensions) or a vanilla equivalent. Keep it that way: add a PlatformExtensions method
// instead of a patch.
@Suppress("unused")
fun lit(text: String) = Regex.escape(text)
val sharedSourcePatches: Map<String, List<Pair<String, String>>> = mapOf()

// NeoForge extension methods that shared classes override (IBlockExtension, IItemExtension, IMenuExtension,
// IBlockEntityExtension). Not called on Fabric unless the Fabric glue (mixins in platform.fabric) calls them; the
// report lists every file (build/reports/rewriteSharedSources/extension-overrides.txt).
val neoForgeExtensionOverrides = listOf(
    "addLandingEffects", "addRunningEffects", "canCatchFire", "canDropFromExplosion", "getCloneItemStack",
    "getFriction", "getLightEmission", "getMaxStackSize", "getPistonPushReaction", "getPlaceSound", "getSoundType",
    "onBlockPlacedBy", "onDataPacket", "onDestroyedByPlayer", "onItemUseFirst", "onNeighborChange",
    "shouldCauseBlockBreakReset", "shouldCauseReequipAnimation", "shouldTriggerClientSideContainerClosingOnOpen",
    "supportsExternalFaceHiding", "handleUpdateTag",
)

// region Client sources (plan section 12.1)
// The client packages and client mixins compile here since the Fabric client pass. NeoForge client API calls in
// shared client code go through endercore's ClientServices (PlatformClient), so only these are left:

// Client source patches (same rules as sharedSourcePatches; merged with them below).
// Empty: the position-aware sound type of ConduitBundleClientEffects goes through EnderIOServices.EXTENSIONS.
val clientSourcePatches: Map<String, List<Pair<String, String>>> = mapOf()

// NeoForge client extension methods that shared client classes override (IBlockEntityRendererExtension).
// getRenderBoundingBox: the capacitor bank display is culled with the block on Fabric (vanilla culling).
val clientExtensionOverrides = listOf("getRenderBoundingBox")

val allSourcePatches: Map<String, List<Pair<String, String>>> =
    (sharedSourcePatches.keys + clientSourcePatches.keys).associateWith {
        sharedSourcePatches[it].orEmpty() + clientSourcePatches[it].orEmpty()
    }

// endregion

// Step 0: copy the shared sources and apply sharedSourcePatches (and clientSourcePatches).
val patchSharedSources = tasks.register<Sync>("patchSharedSources") {
    description = "Copies enderio's shared sources and applies the Fabric source patches."
    from(sharedJavaDir)
    into(layout.buildDirectory.dir("tmp/patchSharedSources"))
    inputs.property("patches", allSourcePatches.toString())
    val patches = allSourcePatches
    val sourceRoot = sharedJavaDir.asFile
    val extensionOverrides = neoForgeExtensionOverrides + clientExtensionOverrides
    inputs.property("extensionOverrides", extensionOverrides)
    val extensionOverridesReport = layout.buildDirectory.file("reports/rewriteSharedSources/extension-overrides.txt")
    outputs.file(extensionOverridesReport)
    doLast {
        // Every patch must match the shared original at least once.
        val problems = mutableListOf<String>()
        for ((file, list) in patches) {
            val target = File(destinationDir, file)
            var text = File(sourceRoot, file).takeIf { it.isFile }?.readText() ?: ""
            for ((regex, replacement) in list) {
                val pattern = Regex(regex)
                if (!pattern.containsMatchIn(text)) {
                    problems += "$file: $regex"
                }
                text = pattern.replace(text, replacement)
            }
            if (target.isFile) {
                target.writeText(text)
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException("enderio-fabric source patches that no longer match (the shared code changed; " +
                "update or remove them in sharedSourcePatches):\n" + problems.joinToString("\n") { "  $it" })
        }

        // NeoForge extension methods (IBlockExtension, IItemExtension, ...) overridden in shared code: on Fabric the
        // vanilla classes have no such method, so @Override would not compile. Drop the annotation; the method stays
        // and simply is not called by vanilla (the Fabric glue calls the ones that matter). Listed in the report.
        val pattern = Regex("@Override(\\s+(?:@[\\w.]+(?:\\([^)]*\\))?\\s+)*(?:public|protected)\\s[^;{=()]*?\\b(" +
            extensionOverrides.joinToString("|") + ")\\s*\\()")
        val report = StringBuilder()
        destinationDir.walkTopDown().filter { it.isFile && it.name.endsWith(".java") }.forEach { file ->
            val text = file.readText()
            val matches = pattern.findAll(text).map { it.groupValues[2] }.toList()
            if (matches.isNotEmpty()) {
                file.writeText(pattern.replace(text, "/* NeoForge extension, no @Override on Fabric */\$1"))
                report.appendLine("${file.relativeTo(destinationDir).invariantSeparatorsPath}: ${matches.joinToString()}")
            }
        }
        val reportFile = extensionOverridesReport.get().asFile
        reportFile.parentFile.mkdirs()
        reportFile.writeText(report.toString())
        logger.lifecycle("Dropped @Override on ${report.lines().count { it.isNotBlank() }} files' NeoForge extension methods, see $reportFile")
    }
}

val graphLibPackage = "dev.gigaherz.graph3"
val graphLibRelocated = "com.enderio.enderio.shadow.graph3"

// Step 1: allow-listed NeoForge names -> com.enderio.core.shim.neoforged (endercore-fabric). Anything else fails, so
// shared code cannot silently grow new loader dependencies.
val rewriteSharedNeoForge = tasks.register<RewriteShimImportsTask>("rewriteSharedNeoForge") {
    description = "Copies enderio's shared sources and rewrites allow-listed NeoForge references to the shim."
    sourceDirs.from(patchSharedSources.map { it.destinationDir })
    toPrefix.set(ShimAllowList.SHIM_PREFIX)
    shimmed.set(ShimAllowList.SHIMMED + ShimAllowList.FABRIC_COMPILE_STUBS)
    passthrough.set(ShimAllowList.PASSTHROUGH)
    excludedPackages.set(excludedSharedPackages)
    excludedFiles.set(excludedSharedFiles)
    outputDir.set(layout.buildDirectory.dir("tmp/rewriteSharedNeoForge"))
    reportFile.set(layout.buildDirectory.file("reports/rewriteSharedSources/neoforge.txt"))
}

// Step 2: GraphLib -> the relocated copy bundled in this jar (isolation rule 2).
val rewriteSharedSources = tasks.register<RewriteShimImportsTask>("rewriteSharedSources") {
    description = "Rewrites GraphLib references to the relocated package."
    sourceDirs.from(rewriteSharedNeoForge.flatMap { it.outputDir })
    fromPrefix.set(graphLibPackage)
    toPrefix.set(graphLibRelocated)
    shimmed.set(listOf(graphLibPackage))
    outputDir.set(layout.buildDirectory.dir("generated/sharedSources/java"))
    reportFile.set(layout.buildDirectory.file("reports/rewriteSharedSources/graphlib.txt"))
}

// GraphLib is Jar-in-Jar on NeoForge. On Fabric it is relocated into com.enderio.enderio.shadow.graph3 and shipped
// as classes of this jar, so no other mod's GraphLib can replace it.
val graphLib = configurations.create("graphLib") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    graphLib(libs.graphlib)
}

val relocateGraphLib = tasks.register<RelocateClassesTask>("relocateGraphLib") {
    jars.from(graphLib)
    relocations.put(graphLibPackage, graphLibRelocated)
    outputDir.set(layout.buildDirectory.dir("relocated/graphlib"))
}
val relocatedGraphLib = files(relocateGraphLib.flatMap { it.outputDir })

sourceSets {
    main {
        java {
            srcDir(rewriteSharedSources.flatMap { it.outputDir })
            srcDir("src/stubs/java")
        }
        compileClasspath += relocatedGraphLib
        runtimeClasspath += relocatedGraphLib
    }

    // Fabric game tests: shared Ender IO game test bodies ported to fabric-gametest-api-v1, the transfer bridge
    // tests (rule 6) and the registry namespace check (rule 3). Own mod id, never part of the published jar.
    create("gametest") {
        compileClasspath += sourceSets.main.get().compileClasspath + sourceSets.main.get().output
        runtimeClasspath += sourceSets.main.get().runtimeClasspath + sourceSets.main.get().output
    }
}

tasks.jar {
    from(relocatedGraphLib)
}

// The datagen output with NeoForge-only data keys translated to Fabric API ones (load conditions, custom ingredient
// types); NeoForge's loot modifiers are left out (Fabric: FabricEnderIOLoot) (isolation rule 3).
val translateSharedData = tasks.register<TranslateNeoForgeDataTask>("translateSharedData") {
    sourceDirs.from(sharedProjectDir.dir("src/generated/resources"))
    excludes.addAll("data/neoforge/", "data/enderio/loot_modifiers/", ".cache/")
    outputDir.set(layout.buildDirectory.dir("generated/translatedData"))
    reportFile.set(layout.buildDirectory.file("reports/translateSharedData/report.txt"))
}

// The hand-written shared assets with NeoForge's model loaders translated to endercore-fabric's (composite block
// models; the datagen output's fluid container item models go through translateSharedData).
val translateSharedAssets = tasks.register<TranslateNeoForgeDataTask>("translateSharedAssets") {
    sourceDirs.from(sharedProjectDir.dir("src/main/resources"))
    excludes.addAll("META-INF/", "data/")
    outputDir.set(layout.buildDirectory.dir("generated/translatedAssets"))
    reportFile.set(layout.buildDirectory.file("reports/translateSharedAssets/report.txt"))
}

tasks.processResources {
    // Shared assets/data and the datagen output. Left out: the NeoForge metadata and mixin configs (Fabric has its
    // own), the access transformer (Fabric: enderio.classtweaker) and NeoForge-only data (loot modifiers, rule 3).
    from(sharedProjectDir.dir("src/main/resources")) {
        exclude("META-INF/accesstransformer.cfg", "enderio.mixins.json", "enderio.neoforge.mixins.json")
        // The NeoForge implementation of enderio's own services; Fabric lists its own (src/main/resources).
        exclude("META-INF/services/com.enderio.enderio.platform.PlatformExtensions")
        // Translated by translateSharedAssets.
        exclude("assets/**")
    }
    from(translateSharedAssets) {
        include("assets/**")
    }
    from(translateSharedData)
    from(rootProject.layout.projectDirectory.file("docs/img/logo.png"))

    duplicatesStrategy = DuplicatesStrategy.FAIL

    val properties = mapOf(
        "version" to project.version.toString(),
        "minecraft_version" to minecraftVersion,
        "fabric_loader_version" to libs.versions.fabricLoader.get(),
        "forge_config_api_port_version" to libs.versions.forgeConfigApiPort.get(),
        "team_reborn_energy_version" to libs.versions.teamRebornEnergy.get(),
    )
    inputs.properties(properties)
    filesMatching("fabric.mod.json") {
        expand(properties)
    }
}

// endregion

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation(libs.fabricLoader)
    implementation(libs.fabricApi)
    implementation(libs.forgeConfigApiPortFabric)
    implementation(libs.teamRebornEnergy)

    // Ender IO bundles EnderCore (Jar-in-Jar on NeoForge, a nested jar here).
    implementation(project(":endercore-fabric"))
    include(project(":endercore-fabric"))

    compileOnly(libs.jetbrainsAnnotations)
    // Shared code uses javax.annotation (package-info nullness defaults), which Fabric's classpath lacks.
    compileOnly("com.google.code.findbugs:jsr305:3.0.2")
}

loom {
    accessWidenerPath = file("src/main/resources/enderio.classtweaker")

    mods {
        create("enderio") {
            sourceSet(sourceSets.main.get())
        }
        create("enderio_fabric_gametest") {
            sourceSet(sourceSets.getByName("gametest"))
        }
    }

    runs {
        named("client") {
            client()
            configName = "Fabric Client"
            runDir("runs/client")
            // Dev only: quit once the client has started (launch smoke test, as endercore-fabric's runClient).
            if (providers.gradleProperty("endercoreStopAfterStart").isPresent) {
                vmArg("-Dendercore.fabric.stopAfterStart=true")
            }
        }
        named("server") {
            server()
            configName = "Fabric Server"
            runDir("runs/server")
            // Dev only: stop the server once it has started (launch smoke test).
            if (providers.gradleProperty("endercoreStopAfterStart").isPresent) {
                vmArg("-Dendercore.fabric.stopAfterStart=true")
            }
        }
        // Boots a server with the gametest source set, runs every game test and exits; fails if a test fails.
        create("gametest") {
            server()
            source(sourceSets.getByName("gametest"))
            configName = "Fabric Game Test Server"
            vmArg("-Dfabric-api.gametest")
            vmArg("-Dfabric-api.gametest.report-file=${layout.buildDirectory.file("test-results/gametest/TEST-gametest.xml").get().asFile}")
            runDir("runs/gametest")
        }
    }
}

// region Compat launch test (isolation rule 8, plan section 12.4)

// Large or mixin-heavy Fabric 26.3 mods that could clash with Ender IO: FCAP (real net.neoforged.* classes, a main
// dependency anyway), Create Fly (Create), multiloader layers with their own event hooks (Architectury, Balm,
// Puzzles Lib, Collective) and mods that mixin into the same vanilla classes (Lithium: entities, levels, hoppers;
// Alternate Current: redstone neighbour updates; FerriteCore: block states; TerraBlender, GeckoLib). Only on the
// compat runs' classpath (own source set), never a dependency of the published jar. Modrinth version ids where the
// version number is the same for several loaders.
val compatMods = configurations.create("compatMods") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    compatMods("maven.modrinth:create-fly:26.3-6.0.9-2")
    compatMods("maven.modrinth:lithium:mc26.3-0.26.3-fabric")
    compatMods("maven.modrinth:ferrite-core:9.0.0-fabric")
    compatMods("maven.modrinth:alternate-current:mc26.3-1.9.0")
    compatMods("maven.modrinth:architectury-api:22.0.5+fabric")
    compatMods("maven.modrinth:balm:26.3.0.3+fabric-26.3")
    compatMods("maven.modrinth:puzzles-lib:b1UA02v8") // 26.3.17 (Fabric)
    compatMods("maven.modrinth:collective:26.3.0-8.86-fabric+forge+neo")
    compatMods("maven.modrinth:geckolib:kSxHvs99") // 5.5.7 (Fabric)
    compatMods("maven.modrinth:terrablender:xirJYe1V") // 26.3.0.0.9 (Fabric)
}

sourceSets {
    create("compat") {
        runtimeClasspath += sourceSets.main.get().runtimeClasspath + sourceSets.main.get().output + compatMods
    }
    // The gametest source set's classes and the compat mods (no sources of its own).
    create("compatGametest") {
        val gametest = sourceSets.getByName("gametest")
        runtimeClasspath += gametest.runtimeClasspath + gametest.output + compatMods
    }
}

val compatServerDir = layout.projectDirectory.dir("runs/compatServer")
val compatGametestDir = layout.projectDirectory.dir("runs/compatGametest")

loom {
    runs {
        // Dedicated server with Ender IO and the compat mods; stops once started (endercore.fabric.stopAfterStart).
        // Needs eula=true in runs/compatServer/eula.txt. checkCompatServerLog then scans the log.
        create("compatServer") {
            server()
            source(sourceSets.getByName("compat"))
            configName = "Fabric Compat Server"
            vmArg("-Dendercore.fabric.stopAfterStart=true")
            runDir("runs/compatServer")
        }
        // Ender IO's Fabric game tests with the compat mods loaded (their mixins change hoppers, redstone, entities).
        create("compatGametest") {
            server()
            source(sourceSets.getByName("compatGametest"))
            configName = "Fabric Compat Game Test Server"
            vmArg("-Dfabric-api.gametest")
            vmArg("-Dfabric-api.gametest.report-file=${layout.buildDirectory.file("test-results/compatGametest/TEST-compatGametest.xml").get().asFile}")
            runDir("runs/compatGametest")
        }
    }
}

val compatLogIds = listOf("enderio", "endercore", "com.enderio", "enderio.mixins.json", "enderio.fabric.mixins.json",
    "enderio.fabric.client.mixins.json", "endercore.mixins.json", "enderio_fabric_gametest")

val checkCompatServerLog = tasks.register<CheckLaunchLogTask>("checkCompatServerLog") {
    logFile.set(compatServerDir.file("logs/latest.log"))
    ownIds.set(compatLogIds)
    startedMarker.set("endercore: server started, stopping")
    reportFile.set(layout.buildDirectory.file("reports/compatServer/report.txt"))
}

val checkCompatGametestLog = tasks.register<CheckLaunchLogTask>("checkCompatGametestLog") {
    logFile.set(compatGametestDir.file("logs/latest.log"))
    ownIds.set(compatLogIds)
    startedMarker.set("required tests passed")
    reportFile.set(layout.buildDirectory.file("reports/compatGametest/report.txt"))
}

tasks.matching { it.name == "runCompatServer" }.configureEach {
    // Start from a fresh world each time.
    val worldDir = compatServerDir.dir("world").asFile
    doFirst { worldDir.deleteRecursively() }
    finalizedBy(checkCompatServerLog)
}
tasks.matching { it.name == "runCompatGametest" }.configureEach {
    finalizedBy(checkCompatGametestLog)
}

// endregion

// region Shared game tests

// Ender IO's NeoForge game tests (enderio/src/gametest) run on Fabric from the same sources: they are copied, NeoForge's
// testframework is rewritten to a small Fabric version of the parts they use (src/gametest/java, package
// com.enderio.enderio.fabric.gametest.testframework), allow-listed NeoForge names go to the shim as for main, and one
// Fabric test class per shared test class is generated (fabric.gametest.shared). Runtime: fabric.gametest.SharedGameTests.
val sharedGametestDir = sharedProjectDir.dir("src/gametest/java")

// Left out (each needs a reason):
val excludedSharedGametests = listOf(
    // The NeoForge test mod (testframework setup); Fabric: src/gametest/java/.../gametests/EnderIOTests.java.
    "com/enderio/enderio/gametests/EnderIOTests.java",
    // Tests of the NeoForge transfer adapters (NeoForge's ResourceHandler/EnergyHandler API). The Fabric bridges have
    // their own tests (TransferInteropGameTests).
    "com/enderio/enderio/gametests/transfer/**",
)

// Test-only rewrites of NeoForge calls (the shipped code has none, see sharedSourcePatches).
val sharedGametestRewrites = listOf(
    "net.neoforged.testframework." to "com.enderio.enderio.fabric.gametest.testframework.",
    // ConduitBreakTests: a fake player that aims at one conduit; Fabric API's FakePlayer has the same constructor.
    "net.neoforged.neoforge.common.util.FakePlayer" to "net.fabricmc.fabric.api.entity.FakePlayer",
    // ConduitBreakTests, HiddenConduitTests: NeoForge's IBlockStateExtension#onDestroyedByPlayer -> the Fabric glue's dispatch.
    "state.onDestroyedByPlayer(helper.getLevel(), " to
        "com.enderio.enderio.platform.fabric.FabricExtensions.destroyedByPlayer(state, helper.getLevel(), ",
)

val copySharedGametests = tasks.register<Sync>("copySharedGametests") {
    description = "Copies enderio's shared game tests and rewrites NeoForge's testframework to the Fabric one."
    from(sharedGametestDir) {
        exclude(excludedSharedGametests)
    }
    into(layout.buildDirectory.dir("tmp/copySharedGametests"))
    val rewrites = sharedGametestRewrites
    inputs.property("rewrites", rewrites.toString())
    filter { line -> rewrites.fold(line) { text, (from, to) -> text.replace(from, to) } }
}

val rewriteSharedGametests = tasks.register<RewriteShimImportsTask>("rewriteSharedGametests") {
    description = "Rewrites allow-listed NeoForge references in the shared game tests to the shim."
    sourceDirs.from(copySharedGametests.map { it.destinationDir })
    toPrefix.set(ShimAllowList.SHIM_PREFIX)
    shimmed.set(ShimAllowList.SHIMMED)
    passthrough.set(ShimAllowList.PASSTHROUGH)
    outputDir.set(layout.buildDirectory.dir("generated/sharedGametests/java"))
    reportFile.set(layout.buildDirectory.file("reports/rewriteSharedGametests/neoforge.txt"))
}

val generateSharedGametestBridges = tasks.register<GenerateSharedGametestBridgesTask>("generateSharedGametestBridges") {
    description = "Generates a Fabric game test class for each shared game test class."
    sourceDir.set(rewriteSharedGametests.flatMap { it.outputDir })
    bridgePackage.set("com.enderio.enderio.fabric.gametest.shared")
    runnerClass.set("com.enderio.enderio.fabric.gametest.SharedGameTests")
    modId.set("enderio_fabric_gametest")
    outputDir.set(layout.buildDirectory.dir("generated/sharedGametestBridges/java"))
    entrypointsFile.set(layout.buildDirectory.file("generated/sharedGametestBridges/entrypoints.txt"))
}

sourceSets.named("gametest") {
    java.srcDir(rewriteSharedGametests.flatMap { it.outputDir })
    java.srcDir(generateSharedGametestBridges.flatMap { it.outputDir })
}

tasks.named<ProcessResources>("processGametestResources") {
    // Test data of the shared game tests (recipes, tags, the legacy world and structure).
    from(sharedProjectDir.dir("src/gametest/resources")) {
        exclude("META-INF/neoforge.mods.toml")
    }
    // The generated test classes are fabric-gametest entrypoints.
    val entrypoints = generateSharedGametestBridges.flatMap { it.entrypointsFile }
    inputs.file(entrypoints)
    filesMatching("fabric.mod.json") {
        val classes = entrypoints.get().asFile.readLines().filter { it.isNotBlank() }
        expand("shared_entrypoints" to classes.joinToString("") { ",\n      \"$it\"" })
    }
}

// endregion

// region Client: unit tests and client game tests (plan section 12.1)

// Rule 4: ModelDataBlockEntityMixin overrides Fabric API's injected RenderDataBlockEntity#getRenderData with its exact
// signature, and only in Ender IO's own model data provider classes (plan section 12.1).
tasks.withType<CheckInjectedInterfacesTask>().configureEach {
    allowedMembers.addAll(listOf(
        "com.enderio.enderio.content.paint.block.entity.SinglePaintedBlockEntity",
        "com.enderio.enderio.foundation.block.entity.MachineBlockEntity",
        "com.enderio.enderio.foundation.block.entity.legacy.LegacyMachineBlockEntity",
        "com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankBlockEntity",
        "com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity",
    ).map { "$it#getRenderData()" })
}

// The shared screenshot scenarios (enderio/src/screenshotTest) with the shim rewrite. Left out: the NeoForge driver
// and test mod, the NeoForge test JEI plugin (Fabric copy in src/clientGametest, registered through the
// jei_mod_plugin entrypoint), and the NeoForge runner with its scenario list; the Fabric client game test has its own
// list (with the jei scenario when JEI is loaded: -PwithIntegrations).
val rewriteScreenshotSources = tasks.register<RewriteShimImportsTask>("rewriteScreenshotSources") {
    description = "Copies the shared screenshot scenarios and rewrites allow-listed NeoForge references to the shim."
    sourceDirs.from(sharedProjectDir.dir("src/screenshotTest/java"))
    toPrefix.set(ShimAllowList.SHIM_PREFIX)
    shimmed.set(ShimAllowList.SHIMMED + ShimAllowList.FABRIC_COMPILE_STUBS)
    passthrough.set(ShimAllowList.PASSTHROUGH)
    excludedPackages.set(listOf(
        "com.enderio.enderio.screenshottests.neoforge",
    ))
    excludedFiles.set(listOf(
        "com/enderio/enderio/screenshottests/jei/ScreenshotJeiPlugin.java",
        "com/enderio/enderio/screenshottests/scenarios/Scenarios.java",
        "com/enderio/enderio/screenshottests/harness/ScreenshotTestRunner.java",
    ))
    outputDir.set(layout.buildDirectory.dir("generated/screenshotSources/java"))
    reportFile.set(layout.buildDirectory.file("reports/rewriteSharedSources/screenshot.txt"))
}

sourceSets {
    // Fabric client game tests (fabric-client-gametest-api-v1): the shared screenshot scenes
    // (enderio/src/screenshotTest, loader-neutral through ClientTestContext) run in a Fabric client and are saved as
    // screenshots. Own mod id, never part of the published jar.
    create("clientGametest") {
        java.srcDir(rewriteScreenshotSources.flatMap { it.outputDir })
        java.srcDir(sharedProjectDir.dir("src/screenshotCheck/java"))
        compileClasspath += sourceSets.main.get().compileClasspath + sourceSets.main.get().output
        runtimeClasspath += sourceSets.main.get().runtimeClasspath + sourceSets.main.get().output
    }
}

dependencies {
    // Unit tests run inside Fabric Loader as a client (fabric-loader-junit): enderio's client mixins are applied.
    testImplementation(libs.junitJupiter)
    testRuntimeOnly(libs.junitPlatformLauncher)
    testImplementation("net.fabricmc:fabric-loader-junit:${libs.versions.fabricLoader.get()}")

    // The test JEI plugin switches JEI's overlay off through JEI's internals (as on NeoForge).
    "clientGametestCompileOnly"(libs.jeiCommon)
}

tasks.test {
    useJUnitPlatform()
    // EnderIOClientMixinTests scans the compiled mod classes for model data providers.
    val classesDir = layout.buildDirectory.dir("classes/java/main")
    systemProperty("enderio.test.classesDir", classesDir.get().asFile.absolutePath)
}

loom {
    mods {
        create("enderio_fabric_client_gametest") {
            sourceSet(sourceSets.getByName("clientGametest"))
        }
    }

    runs {
        // Boots a client with the client game tests, renders a subset of the shared screenshot scenarios and exits;
        // fails if a test fails. Needs a GPU (CI: Xvfb + Mesa). Screenshots: runs/clientGametest/screenshots.
        create("clientGametest") {
            client()
            source(sourceSets.getByName("clientGametest"))
            configName = "Fabric Client Game Test"
            vmArg("-Dfabric.client.gametest")
            // Don't take the focus from the user's current window when the game window opens (SDL3 hint; read from the
            // environment). Input, mouse grab and sound: src/clientGametest mixins and Fabric's client game test API.
            environmentVariable("SDL_WINDOW_ACTIVATE_WHEN_SHOWN", "0")
            runDir("runs/clientGametest")
            // The NeoForge run's player name (Loom picks a random PlayerNNN): the default skin depends on it, and it
            // shows in the inventory and third person shots.
            programArgs("--username", "Dev")
            // Fabric's own references (plan 12.5): compared like NeoForge's; -PupdateScreenshotReferences rewrites them.
            vmArg("-Denderio.screenshots.references=${project.file("src/clientGametest/references").absolutePath}")
            vmArg("-Denderio.screenshots.update_references=${providers.gradleProperty("updateScreenshotReferences").isPresent}")
            // -PscreenshotTests=machines,guis (as :enderio:runClientScreenshotTests); "all" for every scenario (jei and
            // integrations only with -PwithIntegrations).
            providers.gradleProperty("screenshotTests").orNull?.let { vmArg("-Denderio.screenshots.filter=$it") }
        }
    }
}

// The screenshot run's JUnit XML next to the other test results (build/test-results), also when the run failed.
val collectClientGametestResults = tasks.register<Copy>("collectClientGametestResults") {
    from(layout.projectDirectory.file("runs/clientGametest/screenshots/enderio/junit.xml"))
    into(layout.buildDirectory.dir("test-results/clientGametest"))
    rename { "TEST-clientGametest.xml" }
}
tasks.matching { it.name == "runClientGametest" }.configureEach {
    finalizedBy(collectClientGametestResults)
}

// endregion

// region Isolation checks (docs/Isolation-rules.md)

// Rule 8: only classes in com.enderio.enderio (relocated GraphLib included); endercore-fabric may be nested (it nests
// Team Reborn Energy itself), nothing else.
val checkJarPackages = tasks.register<CheckJarPackagesTask>("checkJarPackages") {
    jarFile.set(tasks.jar.flatMap { it.archiveFile })
    allowedPackages.set(listOf("com.enderio.enderio"))
    checkNestedJars.set(true)
    allowedNestedJars.set(listOf("META-INF/jars/endercore-fabric-"))
    reportFile.set(layout.buildDirectory.file("reports/checkJarPackages/report.txt"))
}

// Rules 4/5: members added to foreign classes must be prefixed and must not clash with Fabric API, FCAP, TR Energy
// or endercore.
val injectedInterfaceReferences = configurations.create("injectedInterfaceReferences") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    injectedInterfaceReferences(libs.fabricApi)
    injectedInterfaceReferences(libs.forgeConfigApiPortFabric)
    injectedInterfaceReferences(libs.teamRebornEnergy)
}

val checkInjectedInterfaces = tasks.register<CheckInjectedInterfacesTask>("checkInjectedInterfaces") {
    modJars.from(tasks.jar)
    referenceJars.from(injectedInterfaceReferences)
    referenceJars.from(project(":endercore-fabric").tasks.named("jar"))
    memberPrefix.set("enderio$")
    // endercore-fabric is nested but checked by its own project (prefix endercore$); here it is a reference.
    checkNestedModJars.set(false)
    reportFile.set(layout.buildDirectory.file("reports/checkInjectedInterfaces/report.txt"))
}

// Rule 3 (resources): no data in shared namespaces and no NeoForge-only data (loot modifiers, load conditions,
// ingredient types) in the jar. The registry entries themselves are checked at runtime (RegistryNamespaceGameTests).
val checkJarResources = tasks.register("checkJarResources") {
    group = "verification"
    description = "Checks that the jar ships no data under shared namespaces and no untranslated NeoForge data keys."
    val jarArchive = tasks.jar.flatMap { it.archiveFile }
    inputs.file(jarArchive)
    doLast {
        // Tag contributions to c: and minecraft: are fine (rule 6, the shared convention); loader namespaces are not.
        val forbiddenDirs = listOf("data/neoforge/", "data/forge/", "data/fabric/", "data/enderio/loot_modifiers/")
        val problems = mutableListOf<String>()
        ZipFile(jarArchive.get().asFile).use { zip ->
            for (entry in zip.entries().asSequence()) {
                if (forbiddenDirs.any { entry.name.startsWith(it) }) {
                    problems += entry.name
                } else if (entry.name.startsWith("data/") && entry.name.endsWith(".json")
                    && zip.getInputStream(entry).use { it.readBytes().decodeToString() }
                        .replace("\"neoforge:ingredient_type\"", "").contains("\"neoforge:")) {
                    problems += "${entry.name} (NeoForge key)"
                } else if (entry.name.startsWith("assets/") && entry.name.endsWith(".json")
                    && zip.getInputStream(entry).use { it.readBytes().decodeToString() }.contains("\"neoforge:")) {
                    // NeoForge model loaders/types: Fabric would log a parse error and show a missing model.
                    problems += "${entry.name} (NeoForge model loader or id, see NeoForgeAssetTranslator)"
                }
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException("Forbidden resources in the Fabric jar (isolation rule 3):\n" +
                problems.joinToString("\n") { "  $it" })
        }
    }
}

tasks.check {
    dependsOn(checkJarPackages, checkInjectedInterfaces, checkJarResources)
    // The shared NeoForge game tests must keep compiling (they are the source of the ported Fabric ones).
    dependsOn(":enderio:compileGametestJava")
}

// endregion

// region Integrations (plan section 12, "Integrations")
// Optional third-party integrations, compiled against the mods' Fabric builds: compileOnly, so never nested and never
// required (checkJarPackages keeps checking that). Each one only loads when its mod is present:
//   CC: Tweaked  shared compat.cctweaked, started by EnderIO.init's MOD_INTEGRATIONS (Services.PLATFORM.isModLoaded)
//   Jade         shared compat.jade, registered through Jade's "jade" entrypoint (fabric.mod.json)
//   JEI          shared compat.jei, registered through JEI's "jei_mod_plugin" entrypoint; it uses the client screens,
//                so it is compiled once the client packages are (see jeiCompiled); fluids and the fire crafting
//                scene's NeoForge GUI calls: jeiSourcePatches
//   Curios       no Fabric build: compat.curios stays excluded and src/main/java/.../compat/curios/CuriosCompat.java
//                (same signature) reads the accessory slots of Trinkets Updated through platform.fabric.compat
//   Almost Unified, FTB Ultimine, LaserIO: no 26.3 build for any loader; excluded (Almost Unified: stand-in in src/stubs)
// The glue lives in com.enderio.enderio.platform.fabric.compat. Game tests: IntegrationGameTests, run once without the
// mods (`runGametest`) and once with them (`runGametest -PwithIntegrations`).

dependencies {
    compileOnly(libs.jeiCommonApi)
    compileOnly(libs.jeiFabricApi)
    compileOnly(libs.jadeFabric)
    compileOnly(libs.ccTweakedCoreApi)
    compileOnly(libs.ccTweakedFabricApi)
    compileOnly(libs.trinketsUpdated)

    // Dev runs (game tests, client) with every integration mod. Never part of the jar or the default runs.
    if (providers.gradleProperty("withIntegrations").isPresent) {
        localRuntime(libs.jeiFabric)
        localRuntime(libs.jadeFabric)
        localRuntime(libs.ccTweakedFabric)
        localRuntime(libs.trinketsUpdated)
    }

    // Client renderer compat check (isolation rule 8, client side): Ender IO's models and Fabric renderer API use
    // under Sodium's renderer, e.g. `runClientGametest -PwithSodium`. Dev runs only.
    if (providers.gradleProperty("withSodium").isPresent) {
        localRuntime(libs.sodiumFabric)
    }
}

val integrationPackages = listOf(
    "com.enderio.enderio.compat.cctweaked",
    "com.enderio.enderio.compat.jade",
)
val jeiPackage = "com.enderio.enderio.compat.jei"

// JEI's compat needs com.enderio.enderio.client (screens, widgets, BlockSceneRenderState). It is compiled as soon as
// the Fabric build compiles the client packages, i.e. when rewriteSharedNeoForge leaves no client file out.
val jeiCompiled: Provider<Boolean> = rewriteSharedNeoForge.flatMap { it.excludedFiles }
    .map { files -> files.none { it.startsWith("com/enderio/enderio/client/") } }

rewriteSharedNeoForge.configure {
    val withJei = excludedFiles.get().none { it.startsWith("com/enderio/enderio/client/") }
    excludedPackages.set(excludedSharedPackages - (integrationPackages + (if (withJei) listOf(jeiPackage) else listOf())).toSet())
}

// JEI on Fabric: the fluid ingredient type is FabricTypes.FLUID_STACK (FluidVariant + droplets) instead of NeoForge's
// FluidStack (mB). FabricJeiFluids converts Ender IO's (shim) FluidStacks, amounts and tank capacities. Same rules as
// sharedSourcePatches: each entry must match the shared original, so a change there fails the build.
val JF = "com.enderio.enderio.platform.fabric.compat.jei.FabricJeiFluids"
val jeiFluidPatches = listOf(
    lit("import mezz.jei.api.neoforge.NeoForgeTypes;") to "import mezz.jei.api.fabric.constants.FabricTypes;",
    "\\.addIngredients\\(NeoForgeTypes\\.FLUID_STACK, (.+)\\)$" to ".addIngredients(FabricTypes.FLUID_STACK, $JF.of(\$1))",
    "\\.setFluidRenderer\\(([\\w.]+), " to ".setFluidRenderer($JF.droplets(\$1), ",
)
val jeiSourcePatches: Map<String, List<Pair<String, String>>> = mapOf(
    "com/enderio/enderio/compat/jei/category/VATCategory.java" to jeiFluidPatches + listOf(
        lit(".addFluidStack(recipe.value().output().getFluid(), (long) (recipe.value().output().getAmount()))") to
            ".addFluidStack(recipe.value().output().getFluid(), $JF.droplets(recipe.value().output().getAmount()))",
    ),
    "com/enderio/enderio/compat/jei/category/TankCategory.java" to jeiFluidPatches,
    "com/enderio/enderio/compat/jei/category/SoulEngineCategory.java" to jeiFluidPatches,
    "com/enderio/enderio/compat/jei/category/WeatherChangeCategory.java" to listOf(
        jeiFluidPatches[2],
        lit(".addFluidStack(recipe.value().fluid().getFluid(), recipe.value().fluid().getAmount())") to
            ".addFluidStack(recipe.value().fluid().getFluid(), $JF.droplets(recipe.value().fluid().getAmount()))",
    ),
    "com/enderio/enderio/compat/jei/FilterGhostIngredientHandler.java" to listOf(
        jeiFluidPatches[0],
        lit("ingredient.getType() == NeoForgeTypes.FLUID_STACK") to "ingredient.getType() == FabricTypes.FLUID_STACK",
        lit("(FluidStack) ingredient") to "$JF.toFluidStack(ingredient)",
    ),
)

tasks.named<Sync>("patchSharedSources") {
    inputs.property("jeiPatches", jeiSourcePatches.toString())
    val patches = jeiSourcePatches
    doLast {
        val problems = mutableListOf<String>()
        for ((file, list) in patches) {
            // The copy, after sharedSourcePatches.
            val target = File(destinationDir, file)
            var text = target.takeIf { it.isFile }?.readText() ?: ""
            for ((regex, replacement) in list) {
                val pattern = Regex(regex, RegexOption.MULTILINE)
                if (!pattern.containsMatchIn(text)) {
                    problems += "$file: $regex"
                }
                text = pattern.replace(text, replacement)
            }
            if (target.isFile) {
                target.writeText(text)
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException("enderio-fabric JEI source patches that no longer match (the shared code changed; " +
                "update or remove them in jeiSourcePatches):\n" + problems.joinToString("\n") { "  $it" })
        }
    }
}

// The jei_mod_plugin entrypoint (one line of fabric.mod.json) only ships when compat.jei is compiled.
tasks.processResources {
    inputs.property("jeiCompiled", jeiCompiled)
    val withJei = jeiCompiled
    filesMatching("fabric.mod.json") {
        filter { line -> if (!withJei.get() && line.contains("\"jei_mod_plugin\"")) "" else line }
    }
}

// endregion
