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


// Packages left out for now (plan section 12). The client packages follow the client rewrite (phase 9), the
// integrations get Fabric builds in phase 10. compat.vanilla (spawn eggs) is not an integration and stays.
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

// Client classes that are loader-neutral and used by shared server code: kept. Every other file in
// com.enderio.enderio.client is left out (computed below).
val keptClientFiles = setOf(
    "com/enderio/enderio/client/content/conduits/model/facades/FacadeUtil.java",
)
val sharedJavaDir = sharedProjectDir.dir("src/main/java")
val excludedClientFiles = sharedJavaDir.dir("com/enderio/enderio/client").asFileTree
    .map { it.relativeTo(sharedJavaDir.asFile).invariantSeparatorsPath }
    .filter { it !in keptClientFiles }

// Single shared files left out (each needs a reason; remove an entry once the file compiles on Fabric).
val excludedSharedFiles = listOf(
    // Client mixins (targets are client renderers); they come back with the Fabric client (phase 9).
    "com/enderio/enderio/mixin/GliderRotationMixin.java",
    "com/enderio/enderio/mixin/BlockBreakingFacadeMixin.java",
    // Client-only integration (glider models); EnderIOSelfIntegration only creates it on the physical client.
    "com/enderio/enderio/foundation/integrations/EnderIOSelfClientIntegration.java",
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

// Step 0: copy the shared sources and apply sharedSourcePatches.
val patchSharedSources = tasks.register<Sync>("patchSharedSources") {
    description = "Copies enderio's shared sources and applies the Fabric source patches."
    from(sharedJavaDir)
    into(layout.buildDirectory.dir("tmp/patchSharedSources"))
    inputs.property("patches", sharedSourcePatches.toString())
    val patches = sharedSourcePatches
    val sourceRoot = sharedJavaDir.asFile
    val extensionOverrides = neoForgeExtensionOverrides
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
    excludedFiles.set(excludedSharedFiles + excludedClientFiles)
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

tasks.processResources {
    // Shared assets/data and the datagen output. Left out: the NeoForge metadata and mixin configs (Fabric has its
    // own), the access transformer (Fabric: enderio.classtweaker) and NeoForge-only data (loot modifiers, rule 3).
    from(sharedProjectDir.dir("src/main/resources")) {
        exclude("META-INF/accesstransformer.cfg", "enderio.mixins.json", "enderio.neoforge.mixins.json")
        // The NeoForge implementation of enderio's own services; Fabric lists its own (src/main/resources).
        exclude("META-INF/services/com.enderio.enderio.platform.PlatformExtensions")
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
            vmArg("-Dfabric-api.gametest.report-file=${layout.buildDirectory.file("gametest/report.xml").get().asFile}")
            runDir("runs/gametest")
        }
    }
}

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
    // ConduitBreakTests: NeoForge's IBlockStateExtension#onDestroyedByPlayer -> the Fabric glue's dispatch.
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
