import com.palantir.gradle.gitversion.VersionDetails
import java.net.URI

val libs = versionCatalogs.named("libs")

plugins {
    `java-library`
    `maven-publish`
    idea
    id("com.palantir.git-version")
}

apply(plugin = "net.neoforged.moddev")

group = "com.enderio"

// IDEA no longer automatically downloads sources/javadoc jars for dependencies, so we need to explicitly enable the behavior.
idea {
    module {
        isDownloadSources = true
        isDownloadJavadoc = true
    }
}

dependencies {
    compileOnly(libs.findLibrary("jetbrainsAnnotations").get())

    testImplementation(libs.findLibrary("junitJupiter").get())
    testRuntimeOnly(libs.findLibrary("junitPlatformLauncher").get())
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(arrayOf("-Xmaxerrs", "10000"))
}

tasks.test {
    useJUnitPlatform()
}

// Isolation rule 8: the jar must only contain classes in the mod's own packages.
// Each project sets `allowedPackages`; the Fabric jar will get the same check once it exists.
val checkJarPackages = tasks.register<CheckJarPackagesTask>("checkJarPackages") {
    jarFile.set(tasks.named<Jar>("jar").flatMap { it.archiveFile })
    reportFile.set(layout.buildDirectory.file("reports/checkJarPackages/report.txt"))
}

tasks.named("check") {
    dependsOn(checkJarPackages)
}

// Fabric port progress metric (docs/fabric-port-plan.md): counts net.neoforged references in src/main/java that the
// shim allow-list does not cover, per package. Report only: writes no sources, never fails, and nothing depends on it.
tasks.register<RewriteShimImportsTask>("shimReport") {
    group = "porting"
    description = "Prints the per-package count of NeoForge references the Fabric shim does not cover."
    sourceDirs.from(layout.projectDirectory.dir("src/main/java"))
    toPrefix.set(ShimAllowList.SHIM_PREFIX)
    shimmed.set(ShimAllowList.SHIMMED)
    passthrough.set(ShimAllowList.PASSTHROUGH)
    // NeoForge platform service implementations; they move to the NeoForge project in plan phase 4.
    excludedPackages.add("com.enderio.core.platform.neoforge")
    // enderio's NeoForge entry point, event subscribers and capability glue (same move in phase 4).
    excludedPackages.add("com.enderio.enderio.platform.neoforge")
    failOnViolation.set(false)
    writeSources.set(false)
    logSummary.set(true)
    summaryDepth.set(providers.gradleProperty("shimReportDepth").map { it.toInt() }.orElse(5))
    outputDir.set(layout.buildDirectory.dir("tmp/shimReport"))
    reportFile.set(layout.buildDirectory.file("reports/shimReport/report.txt"))
    // The summary is printed on every run, so never skip it as up to date.
    outputs.upToDateWhen { false }
}

publishing {
    repositories {
        if (System.getenv("RVR_MAVEN_USER") != null) {
            maven {
                name = "Rover656"
                url = URI("https://maven.rover656.dev/releases")
                credentials {
                    username = System.getenv("RVR_MAVEN_USER")
                    password = System.getenv("RVR_MAVEN_PASSWORD")
                }
            }
        }
    }
}

// TODO: Make this work outside of a git context.
val versionDetails: groovy.lang.Closure<VersionDetails> by extra
var details = versionDetails()

// TODO: Palantir doesn't let us filter for v prefixes on tags, this could cause issues if we tag anything else.
//       this plugin isn't perfect, but it'll do in the short term.
val tagVersion = Regex("""\d+(\.\d+)+(-\w+)?""").find(details.lastTag)?.value ?: "1.0.0"

// Without - metadata for dev builds
val strippedTagVersion = Regex("""\d+(\.\d+)+""").find(details.lastTag)?.value ?: "1.0.0"

if (details.commitDistance == 0 && details.isCleanTag) {
    version = tagVersion
} else if (details.branchName != null) {
    version = "$strippedTagVersion.${details.commitDistance}-${details.branchName.replace("/", "-")}+${details.gitHash}"
} else {
    version = "$strippedTagVersion.${details.commitDistance}-dev+${details.gitHash}"
}
