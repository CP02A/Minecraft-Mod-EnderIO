plugins {
    `kotlin-dsl`
}

repositories {
    gradlePluginPortal()
    mavenCentral()
}

dependencies {
    implementation("com.palantir.git-version:com.palantir.git-version.gradle.plugin:4.0.0")
    // CheckInjectedInterfacesTask reads class files (Java 25 needs ASM 9.8+).
    implementation("org.ow2.asm:asm-tree:9.9.1")
    // RelocateClassesTask (Fabric: relocating bundled libraries, isolation rule 2).
    implementation("org.ow2.asm:asm-commons:9.9.1")

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

// The root build's `nonUiTest` (standard command) also runs these tests: buildSrc is built before the root build is
// configured, so its tests run after (finalize) the jar here, only when the root build was started with `nonUiTest`.
if (gradle.parent?.startParameter?.taskNames?.any { it.substringAfterLast(':') == "nonUiTest" } == true) {
    tasks.jar { finalizedBy(tasks.test) }
}
