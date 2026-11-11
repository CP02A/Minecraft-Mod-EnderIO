// endercore for Fabric (docs/fabric-port-plan.md, hybrid approach).
//
// The shared endercore sources are not moved: this project copies endercore/src/main/java (minus the NeoForge
// platform implementations), rewrites the allow-listed NeoForge imports to the mod-specific shim package
// (com.enderio.core.shim.neoforged, isolation rule 1) and compiles them together with:
//   src/shim/java   the shim types (DeferredRegister family, FluidStack, IPayloadContext, ...)
//   src/stubs/java  compile stubs for the deprecated NeoForge bridges still in shared code (they throw; see
//                   ShimAllowList.FABRIC_COMPILE_STUBS and the plan, section 10)
//   src/main/java   the Fabric platform services (com.enderio.core.platform.fabric), entry points and mixins
// The NeoForge build (:endercore) is unaffected.

plugins {
    `java-library`
    id("net.fabricmc.fabric-loom")
}

group = "com.enderio"
base.archivesName = "endercore-fabric"

// Same (git-derived) version as the NeoForge endercore jar.
evaluationDependsOn(":endercore")
version = project(":endercore").version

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
val sharedProjectDir = rootProject.layout.projectDirectory.dir("endercore")

// region Shared sources

// Shared files the Fabric build leaves out for now. Each needs a reason (plan section 10); remove an entry once the
// file compiles on Fabric.
val excludedSharedFiles = listOf(
    // Deprecated facade over NeoForgeTransferAdapters (NeoForge ResourceHandler/EnergyHandler types). Use Services.TRANSFER.
    "com/enderio/core/common/transfer/TransferAdapters.java",
    // Deprecated subclass of NeoForgeStrictItemFluidHandler. Use PlatformTransfer.exposeItemFluids(..., Predicate, ...).
    "com/enderio/core/common/capability/StrictFluidHandlerItemStack.java",
    // Fluid builder API built on NeoForge FluidType/BaseFlowingFluid (plan phase 3c: FluidProperties + platform factory).
    "com/enderio/core/common/registries/FluidDeferredRegister.java",
    "com/enderio/core/common/registries/FluidDeferredHolders.java",
    // Client fluid models for FluidDeferredRegister (and its RegisterFluidModelsEvent overload).
    "com/enderio/core/client/fluid/FluidModelRegistration.java",
    // Client code using members NeoForge adds to vanilla client classes; the NeoForge client is being rewritten in
    // these files, so they wait for the Fabric client phase (plan phase 9) instead of being changed now:
    // FluidModel#fluidTintSource (NeoForge's FluidModel), and the classes rendering fluids through it.
    "com/enderio/core/client/fluid/FluidClientUtil.java",
    "com/enderio/core/client/FluidRendererUtil.java",
    "com/enderio/core/client/item/FluidBarDecorator.java",
    // AbstractContainerScreen#renderSlotContents hook and Screen#getMinecraft.
    "com/enderio/core/client/gui/screen/EnderContainerScreen.java",
    // Gui#pushScreenLayer/popScreenLayer.
    "com/enderio/core/client/gui/widgets/BaseEnumPickerWidget.java",
)

// Step 1: allow-listed NeoForge names -> com.enderio.core.shim.neoforged (plus the compile stubs). Fails on any other
// NeoForge reference, so shared code cannot silently grow new loader dependencies.
val rewriteSharedNeoForge = tasks.register<RewriteShimImportsTask>("rewriteSharedNeoForge") {
    description = "Copies endercore's shared sources and rewrites allow-listed NeoForge references to the shim."
    sourceDirs.from(sharedProjectDir.dir("src/main/java"))
    toPrefix.set(ShimAllowList.SHIM_PREFIX)
    shimmed.set(ShimAllowList.SHIMMED + ShimAllowList.FABRIC_COMPILE_STUBS)
    passthrough.set(ShimAllowList.PASSTHROUGH)
    // The NeoForge platform implementations, and datagen helpers (datagen runs on NeoForge; the generated resources
    // are shared). SubRecipeProvider needs the not yet shimmed fluids.crafting ingredients.
    excludedPackages.addAll("com.enderio.core.platform.neoforge", "com.enderio.core.data")
    excludedFiles.set(excludedSharedFiles)
    outputDir.set(layout.buildDirectory.dir("tmp/rewriteSharedNeoForge"))
    reportFile.set(layout.buildDirectory.file("reports/rewriteSharedSources/neoforge.txt"))
}

// Step 2: deprecated shared bridges that import NeoForge platform classes -> Fabric legacy stubs.
val rewriteSharedSources = tasks.register<RewriteShimImportsTask>("rewriteSharedSources") {
    description = "Rewrites the remaining NeoForge platform imports of shared code to Fabric legacy stubs."
    sourceDirs.from(rewriteSharedNeoForge.flatMap { it.outputDir })
    fromPrefix.set(ShimAllowList.NEOFORGE_PLATFORM_PREFIX)
    toPrefix.set(ShimAllowList.FABRIC_LEGACY_PREFIX)
    shimmed.set(ShimAllowList.FABRIC_LEGACY_STUBS)
    outputDir.set(layout.buildDirectory.dir("generated/sharedSources/java"))
    reportFile.set(layout.buildDirectory.file("reports/rewriteSharedSources/platform.txt"))
}

sourceSets {
    main {
        java {
            srcDir(rewriteSharedSources.flatMap { it.outputDir })
            srcDir("src/shim/java")
            srcDir("src/stubs/java")
        }
    }

    // Fabric game tests (transfer bridges, isolation checks). Own mod id, never part of the published jar.
    create("gametest") {
        compileClasspath += sourceSets.main.get().compileClasspath + sourceSets.main.get().output
        runtimeClasspath += sourceSets.main.get().runtimeClasspath + sourceSets.main.get().output
    }
}

tasks.processResources {
    // Shared assets/data. META-INF/services lists the NeoForge implementations; Fabric has its own.
    from(sharedProjectDir.dir("src/main/resources")) {
        exclude("META-INF/services/**")
    }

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
    // Provides ModConfigSpec and the FML config classes under their NeoForge names. Required dependency, not bundled.
    implementation(libs.forgeConfigApiPortFabric)
    // Team Reborn Energy: the standard Fabric energy API (isolation rule 6). Bundled as a nested jar (its own mod id).
    implementation(libs.teamRebornEnergy)
    include(libs.teamRebornEnergy)

    compileOnly(libs.jetbrainsAnnotations)
    // Shared code uses javax.annotation (package-info nullness defaults), which Fabric's classpath lacks.
    compileOnly("com.google.code.findbugs:jsr305:3.0.2")
}

loom {
    mods {
        create("endercore") {
            sourceSet(sourceSets.main.get())
        }
        create("endercore_gametest") {
            sourceSet(sourceSets.getByName("gametest"))
        }
    }

    runs {
        named("client") {
            client()
            configName = "Fabric Client"
            runDir("runs/client")
            // Dev only: quit once the client is up (launch smoke test; also loads the client mixin targets).
            if (providers.gradleProperty("endercoreStopAfterStart").isPresent) {
                vmArg("-Dendercore.fabric.stopAfterStart=true")
            }
        }
        named("server") {
            server()
            configName = "Fabric Server"
            runDir("runs/server")
            // Dev only: stop the server once it has started, so `runServer` works as a launch smoke test.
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

// Rule 8: only classes in com.enderio.core (shim included); Team Reborn Energy may be nested, nothing else.
val checkJarPackages = tasks.register<CheckJarPackagesTask>("checkJarPackages") {
    jarFile.set(tasks.jar.flatMap { it.archiveFile })
    allowedPackages.set(listOf("com.enderio.core"))
    checkNestedJars.set(true)
    allowedNestedJars.set(listOf("META-INF/jars/energy-"))
    reportFile.set(layout.buildDirectory.file("reports/checkJarPackages/report.txt"))
}

// Rules 4/5: members added to foreign classes must be prefixed and must not clash with Fabric API, FCAP or TR Energy.
val injectedInterfaceReferences = configurations.create("injectedInterfaceReferences") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    // The fabric-api bundle jar (all modules nested), read with its nested jars.
    injectedInterfaceReferences(libs.fabricApi)
    injectedInterfaceReferences(libs.forgeConfigApiPortFabric)
    injectedInterfaceReferences(libs.teamRebornEnergy)
}

val checkInjectedInterfaces = tasks.register<CheckInjectedInterfacesTask>("checkInjectedInterfaces") {
    modJars.from(tasks.jar)
    referenceJars.from(injectedInterfaceReferences)
    memberPrefix.set("endercore$")
    allowedMembers.addAll(
        // NeoForge's exact signature, so the shared RecipeLookup compiles unchanged (plan section 10). Still checked
        // for clashes against the reference jars.
        "net.minecraft.world.item.crafting.RecipeManager#recipeMap",
    )
    reportFile.set(layout.buildDirectory.file("reports/checkInjectedInterfaces/report.txt"))
}

tasks.check {
    dependsOn(checkJarPackages, checkInjectedInterfaces)
    // The shared sources this jar is built from must stay within the shim allow-list (checked on the originals).
    dependsOn(":endercore:checkSharedSources")
}

// endregion
