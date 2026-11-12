val minecraftVersion: String by project
val minecraftVersionRange: String by project
val neoForgeVersionRange: String by project
val loaderVersionRange: String by project

plugins {
    id("mod-common-conventions")
}

dependencies {
    testImplementation(libs.junitJupiter)
    testRuntimeOnly(libs.junitPlatformLauncher)
    testImplementation(libs.neoforgeTestFramework)
}

tasks.test {
    useJUnitPlatform()
}

tasks.named<CheckJarPackagesTask>("checkJarPackages") {
    allowedPackages.set(listOf("com.enderio.core"))
}

// Guards endercore's shared sources (everything but com.enderio.core.platform.neoforge, which becomes the NeoForge
// project in plan phase 4): fails on NeoForge references outside the shim allow-list, and on shared code importing
// the NeoForge platform implementations, unless the reference is listed in shared-sources-baseline.txt.
// Part of `check` since the baseline became empty; keep it empty (fix new references instead of listing them).
val sharedSourcesBaseline = layout.projectDirectory.file("shared-sources-baseline.txt")

val checkSharedNeoForgeReferences = tasks.register<RewriteShimImportsTask>("checkSharedNeoForgeReferences") {
    group = "verification"
    description = "Fails if endercore shared code gains NeoForge references the Fabric shim does not cover."
    sourceDirs.from(layout.projectDirectory.dir("src/main/java"))
    toPrefix.set(ShimAllowList.SHIM_PREFIX)
    shimmed.set(ShimAllowList.SHIMMED)
    passthrough.set(ShimAllowList.PASSTHROUGH)
    excludedPackages.add("com.enderio.core.platform.neoforge")
    baselineFile.set(sharedSourcesBaseline)
    writeSources.set(false)
    outputDir.set(layout.buildDirectory.dir("tmp/checkSharedNeoForgeReferences"))
    reportFile.set(layout.buildDirectory.file("reports/checkSharedSources/neoforge.txt"))
}

val checkSharedLoaderImports = tasks.register<RewriteShimImportsTask>("checkSharedLoaderImports") {
    group = "verification"
    description = "Fails if endercore shared code imports the NeoForge platform implementations."
    sourceDirs.from(layout.projectDirectory.dir("src/main/java"))
    fromPrefix.set("com.enderio.core.platform.neoforge")
    toPrefix.set("com.enderio.core.platform.neoforge")
    shimmed.set(emptyList())
    excludedPackages.add("com.enderio.core.platform.neoforge")
    baselineFile.set(sharedSourcesBaseline)
    writeSources.set(false)
    outputDir.set(layout.buildDirectory.dir("tmp/checkSharedLoaderImports"))
    reportFile.set(layout.buildDirectory.file("reports/checkSharedSources/loader-imports.txt"))
}

val checkSharedSources = tasks.register("checkSharedSources") {
    group = "verification"
    description = "Checks that endercore shared code only uses shim-allow-listed NeoForge APIs and platform services."
    dependsOn(checkSharedNeoForgeReferences, checkSharedLoaderImports)
}

tasks.named("check") {
    dependsOn(checkSharedSources)
}

neoForge {
    enable {
        version = libs.versions.neoforge.get()
        isDisableRecompilation = System.getenv("CI") == "true"
    }

    mods {
        create("endercore") {
            sourceSet(sourceSets["main"])
        }
    }

    unitTest {
        enable()
        testedMod = mods["endercore"]
    }
}

// Expand variables in mods.toml
var generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    val replaceProperties = mapOf(
            "mod_version" to project.version,
            "minecraft_version_range" to libs.versions.minecraft.get(),
            "neoforge_version" to libs.versions.neoforge.get(),
            "loader_version_range" to "[4,)", // TODO
    )

    inputs.properties(replaceProperties)
    expand(replaceProperties)
    from("src/main/templates")
    into("build/generated/sources/modMetadata")
}

// Add results to source set and to IDE sync
sourceSets.main.get().resources.srcDir(generateModMetadata)
neoForge.ideSyncTask(generateModMetadata)

publishing {
    publications {
        create<MavenPublication>("endercore") {
            groupId = "com.enderio"
            artifactId = "endercore"
            version = "${project.version}"

            from(components["java"])

            pom {
                name.set("EnderCore")
                description.set("Ender Core is the library mod backing Ender IO")
                url.set("https://github.com/Team-EnderIO/EnderCore")

                licenses {
                    license {
                        name.set("Unlicense")
                        url.set("https://github.com/Team-EnderIO/EnderCore/blob/dev/1.21/LICENSE.txt")
                    }
                }

                scm {
                    url.set("https://github.com/Team-EnderIO/EnderCore.git")
                }
            }
        }
    }
}
