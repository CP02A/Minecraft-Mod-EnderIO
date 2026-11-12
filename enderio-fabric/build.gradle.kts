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

// Source patches applied to the copy before the rewrite: the smallest Fabric-only changes for NeoForge API *calls*
// in shared code that are not decoupled yet (NeoForge-patched vanilla overloads, extension methods without an
// import). Each entry is a regex (literal text through lit()) and its replacement, applied to the whole file; each
// must match at least once in the shared original, so the build fails as soon as the shared code changes (then
// update or delete the entry). Most calls go to platform.fabric.FabricExtensions (NeoForge's default behaviour plus
// Ender IO's own overrides). This list is the decoupling inventory for shared server code (plan section 12).
fun lit(text: String) = Regex.escape(text)
val FX = "com.enderio.enderio.platform.fabric.FabricExtensions"
val sharedSourcePatches: Map<String, List<Pair<String, String>>> = mapOf(
    // Custom feature flags are NeoForge only (META-INF/feature_flags.json): the content is always enabled on Fabric.
    "com/enderio/enderio/init/EIOFeatureFlags.java" to listOf(
        "FeatureFlags\\.REGISTRY\\s*\\.getFlag\\(Identifier\\.fromNamespaceAndPath\\(EnderIO\\.MOD_ID, \"(\\w+)\"\\)\\)" to
            "FeatureFlags.VANILLA /* enderio-fabric patch: no custom feature flags, \"\$1\" always enabled */",
    ),
    // NeoForge's creative tab builder (no-arg builder, tab ordering, search bar) -> Fabric's.
    "com/enderio/enderio/init/EIOCreativeTabs.java" to listOf(
        lit("CreativeModeTab.builder()") to "net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder()",
        lit(".withTabsBefore(CreativeModeTabs.SPAWN_EGGS)") to "",
        lit(".withSearchBar()") to "",
    ),
    // Position-aware block hooks (IBlockExtension / IBlockStateExtension).
    "com/enderio/enderio/content/conduits/bundle/ConduitBundleBlock.java" to listOf(
        lit("super.getCloneItemStack(level, pos, state, includeData, player)") to
            "super.getCloneItemStack(level, pos, state, includeData)",
        lit("targetState.getBlock().getCloneItemStack(level, newTarget.getBlockPos(), targetState, includeData, player)") to
            "targetState.getCloneItemStack(level, newTarget.getBlockPos(), includeData)",
        lit("super.onDestroyedByPlayer(state, level, pos, player, toolStack, willHarvest, fluid)") to
            "$FX.onDestroyedByPlayer(level, pos, fluid)",
        lit("blockState.getSoundType(level, pos, player)") to "$FX.getSoundType(blockState, level, pos, player)",
        lit("conduitBundle.getFacadeBlock().defaultBlockState(), pos)") to "conduitBundle.getFacadeBlock().defaultBlockState())",
        lit("conduitBundle.getFacadeBlock().defaultBlockState(), blockpos)") to "conduitBundle.getFacadeBlock().defaultBlockState())",
        lit("block.getLightEmission(block.defaultBlockState(), level, pos)") to "block.defaultBlockState().getLightEmission()",
        lit("super.getLightEmission(state, level, pos)") to "state.getLightEmission()",
        lit("block.getFriction(block.defaultBlockState(), level, pos, entity)") to
            "$FX.getFriction(block.defaultBlockState(), level, pos, entity)",
        lit("super.getFriction(state, level, pos, entity)") to "super.getFriction()",
        lit("facade.get().getSoundType(facade.get().defaultBlockState(), level, pos, entity)") to
            "$FX.getSoundType(facade.get().defaultBlockState(), level, pos, entity)",
        lit("super.getSoundType(state, level, pos, entity)") to "state.getSoundType()",
    ),
    "com/enderio/enderio/content/paint/PaintUtils.java" to listOf(
        lit("block.getSoundType(block.defaultBlockState(), level, pos, player)") to
            "$FX.getSoundType(block.defaultBlockState(), level, pos, player)",
        lit("paintedBlock.getPaintState(level, pos).getSoundType(level, pos, player)") to
            "$FX.getSoundType(paintedBlock.getPaintState(level, pos), level, pos, player)",
    ),
    "com/enderio/enderio/content/paint/item/PaintedBlockItem.java" to listOf(
        lit("super.getPlaceSound(state, level, pos, player)") to "super.getPlaceSound(state)",
    ),
    // NeoForge's default handleUpdateTag body (the block entity is not an EnderBlockEntity).
    "com/enderio/enderio/content/paint/block/entity/SinglePaintedBlockEntity.java" to listOf(
        lit("handleUpdateTag(input);") to "loadWithComponents(input);",
    ),
    "com/enderio/enderio/content/cold_fire/ColdFireBlock.java" to listOf(
        "this\\.canCatchFire\\(" to "$FX.canCatchFire(",
    ),
    "com/enderio/enderio/content/storage/fluid_tank/FluidTankBlock.java" to listOf(
        lit("FluidTankBlockEntity.TANK.getFluid(tank).getFluid().getFluidType().getLightLevel()") to
            "$FX.getFluidLightLevel(FluidTankBlockEntity.TANK.getFluid(tank).getFluid())",
        lit("super.getLightEmission(state, level, pos)") to "state.getLightEmission()",
    ),
    "com/enderio/enderio/foundation/block/legacy/LegacyMachineBlock.java" to listOf(
        lit("super.getLightEmission(state, level, pos)") to "state.getLightEmission()",
        lit("super.onNeighborChange(state, level, pos, neighbor);") to "",
    ),
    "com/enderio/enderio/foundation/block/EIOEntityBlock.java" to listOf(
        lit("super.onNeighborChange(state, level, pos, neighbor);") to "",
    ),
    "com/enderio/enderio/content/storage/fluid_tank/FluidTankBlockItem.java" to listOf(
        lit("fluid.getFluid().getFluidType().getDescription()") to "$FX.getFluidDescription(fluid.getFluid())",
    ),
    // Item hooks (IItemExtension / IItemStackExtension).
    "com/enderio/enderio/content/capacitors/CapacitorItem.java" to listOf(
        lit("super.onItemUseFirst(stack, context)") to "net.minecraft.world.InteractionResult.PASS",
    ),
    "com/enderio/enderio/content/conduits/probe/ConduitProbeItem.java" to listOf(
        lit("super.onItemUseFirst(stack, context)") to "net.minecraft.world.InteractionResult.PASS",
    ),
    "com/enderio/enderio/content/tools/YetaWrenchItem.java" to listOf(
        lit("super.onItemUseFirst(stack, context)") to "net.minecraft.world.InteractionResult.PASS",
    ),
    "com/enderio/enderio/content/tools/PoweredToggledItem.java" to listOf(
        lit("super.shouldCauseReequipAnimation(oldStack, newStack, true)") to "oldStack != newStack",
    ),
    "com/enderio/enderio/content/machines/farming_station/FarmingStationBlockEntity.java" to listOf(
        lit("dummy.getEnchantmentLevel(fortuneEnchantment)") to "$FX.getEnchantmentLevel(dummy, fortuneEnchantment)",
    ),
    "com/enderio/enderio/content/storage/fluid_tank/FluidTankBlockEntity.java" to listOf(
        lit("item.getEnchantmentLevel(mendingEnchantment)") to "$FX.getEnchantmentLevel(item, mendingEnchantment)",
    ),
    "com/enderio/enderio/content/storage/fluid_tank/InternalTankTasks.java" to listOf(
        lit("tool.getEnchantmentLevel(mendingEnchantment)") to "$FX.getEnchantmentLevel(tool, mendingEnchantment)",
        lit("tool.getXpRepairRatio()") to "$FX.getXpRepairRatio(tool)",
    ),
    "com/enderio/enderio/content/machines/slicer/SlicerRecipeManager.java" to listOf(
        lit("ingredient.isCustom()") to "$FX.isCustom(ingredient)",
    ),
    "com/enderio/enderio/content/conduits/ConduitBlockItem.java" to listOf(
        lit("tooltipFlag.hasShiftDown()") to "$FX.hasShiftDown(tooltipFlag)",
    ),
    "com/enderio/enderio/content/conduits/facades/ConduitFacadeItem.java" to listOf(
        lit("tooltipFlag.hasShiftDown()") to "$FX.hasShiftDown(tooltipFlag)",
    ),
    "com/enderio/enderio/content/conduits/type/fluid/FluidConduit.java" to listOf(
        lit("tooltipFlag.hasShiftDown()") to "$FX.hasShiftDown(tooltipFlag)",
    ),
    "com/enderio/enderio/content/conduits/type/item/ItemConduit.java" to listOf(
        lit("tooltipFlag.hasShiftDown()") to "$FX.hasShiftDown(tooltipFlag)",
    ),
    // Entity hooks (IEntityExtension#getPersistentData).
    "com/enderio/enderio/content/machines/powered_spawner/MobSpawnTask.java" to listOf(
        lit("mob.getPersistentData()") to "$FX.getPersistentData(mob)",
    ),
    // Slot#setBackground (NeoForge): empty-slot icons are client-only, left out until the Fabric client phase.
    "com/enderio/enderio/foundation/menu/PoweredMachineMenu.java" to listOf(
        lit(".setBackground(EMPTY_CAPACITOR_SLOT)") to "",
    ),
    "com/enderio/enderio/content/machines/wired_charger/WiredChargerMenu.java" to listOf(
        lit(".setBackground(InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD)") to "",
    ),
)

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
    // NeoForge's GUI extensions (picture-in-picture, scissor stack, multi-layer block models) -> endercore's
    // ClientServices, as the rest of the client code does (they come with the Fabric client).
    "com/enderio/enderio/compat/jei/category/FireCraftingCategory.java" to listOf(
        lit("guiGraphics.submitPictureInPictureRenderState(") to
            "com.enderio.core.platform.client.ClientServices.CLIENT.submitPictureInPicture(guiGraphics, ",
        lit("guiGraphics.peekScissorStack()") to
            "com.enderio.core.platform.client.ClientServices.CLIENT.currentScissor(guiGraphics)",
        lit("collector.submitMultiLayerBlockModel(") to
            "com.enderio.core.platform.client.ClientServices.CLIENT.submitMultiLayerBlockModel(collector, ",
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
