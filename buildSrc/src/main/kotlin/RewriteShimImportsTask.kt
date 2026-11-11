import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.SkipWhenEmpty
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Copies shared (NeoForge-API) Java sources for the Fabric build and rewrites the NeoForge references the shim
 * covers to the mod-specific shim package (isolation rule 1). See [ShimImportRewriter] and `docs/fabric-port-plan.md`.
 *
 * The NeoForge build compiles the original sources, so it is unaffected. Non-Java files are copied unchanged.
 * Any `net.neoforged` reference outside [shimmed] and [passthrough] fails the task (with [failOnViolation]) and is
 * listed in [reportFile].
 *
 * Usage in the future Fabric project:
 * ```
 * val rewriteCommon = tasks.register<RewriteShimImportsTask>("rewriteCommonSources") {
 *     sourceDirs.from(project(":common").file("src/main/java"))
 *     toPrefix.set("com.enderio.core.shim.neoforged")
 *     shimmed.addAll("net.neoforged.neoforge.registries.DeferredRegister", ...)
 *     passthrough.addAll("net.neoforged.neoforge.common.ModConfigSpec", "net.neoforged.fml.config")
 *     outputDir.set(layout.buildDirectory.dir("generated/shimmedSources/java"))
 *     reportFile.set(layout.buildDirectory.file("reports/rewriteShimImports/report.txt"))
 * }
 * sourceSets.main { java.srcDir(rewriteCommon) }
 * ```
 */
abstract class RewriteShimImportsTask : DefaultTask() {

    /** Source roots to copy; paths below each root are kept. */
    @get:InputFiles
    @get:SkipWhenEmpty
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDirs: ConfigurableFileCollection

    @get:Input
    abstract val fromPrefix: Property<String>

    /** Shim package that replaces [fromPrefix], e.g. `com.enderio.core.shim.neoforged`. */
    @get:Input
    abstract val toPrefix: Property<String>

    /** Packages/classes the shim provides; references to them are rewritten. */
    @get:Input
    abstract val shimmed: ListProperty<String>

    /** Packages/classes another mod provides under the real name on the target loader; references are kept. */
    @get:Input
    abstract val passthrough: ListProperty<String>

    @get:Input
    abstract val failOnViolation: Property<Boolean>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    init {
        group = "build"
        description = "Copies shared sources and rewrites NeoForge references to the mod-specific shim package."
        fromPrefix.convention("net.neoforged")
        passthrough.convention(emptyList())
        failOnViolation.convention(true)
    }

    @TaskAction
    fun rewrite() {
        val rewriter = ShimImportRewriter(fromPrefix.get(), toPrefix.get(), shimmed.get(), passthrough.get())
        val out = outputDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()

        var files = 0
        var changedFiles = 0
        var references = 0
        val violations = sortedMapOf<String, List<ShimImportRewriter.Violation>>()

        for (root in sourceDirs.files.filter { it.isDirectory }) {
            root.walkTopDown().filter { it.isFile }.forEach { file ->
                val relative = file.relativeTo(root).invariantSeparatorsPath
                val target = File(out, relative)
                target.parentFile.mkdirs()
                if (!file.name.endsWith(".java")) {
                    file.copyTo(target, overwrite = true)
                    return@forEach
                }
                files++
                val result = rewriter.rewrite(file.readText())
                target.writeText(result.text)
                if (result.changed) changedFiles++
                references += result.rewritten
                if (result.violations.isNotEmpty()) violations[relative] = result.violations
            }
        }

        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        report.writeText(buildString {
            appendLine("java files: $files, rewritten files: $changedFiles, rewritten references: $references")
            appendLine("shim package: ${toPrefix.get()}")
            appendLine("files with unshimmed ${fromPrefix.get()} references: ${violations.size}")
            violations.forEach { (file, list) -> list.forEach { appendLine("  $file $it") } }
        })

        if (violations.isNotEmpty() && failOnViolation.get()) {
            val names = violations.values.flatten().map { it.name }.distinct().sorted()
            throw GradleException(
                "${violations.size} files use ${fromPrefix.get()} APIs the shim does not cover " +
                    "(move them behind a platform service or extend the shim), see $report:\n" +
                    names.take(30).joinToString("\n") { "  $it" } +
                    (if (names.size > 30) "\n  ... (${names.size - 30} more)" else "")
            )
        }
        logger.lifecycle("Rewrote $references references in $changedFiles of $files files to ${toPrefix.get()}")
    }
}
