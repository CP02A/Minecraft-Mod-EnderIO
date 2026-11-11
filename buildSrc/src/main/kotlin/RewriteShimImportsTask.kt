import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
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

    /** Write the rewritten copy to [outputDir]. Off for report-only runs (`shimReport`). */
    @get:Input
    abstract val writeSources: Property<Boolean>

    /**
     * Package depth of the per-package summary, e.g. 5 groups `com.enderio.enderio.content.conduits.*` together.
     * 0 or less means the full package of each file.
     */
    @get:Input
    abstract val summaryDepth: Property<Int>

    /**
     * Dotted packages (with their subpackages) to leave out completely, e.g. loader-specific implementations that
     * still live in the shared source set.
     */
    @get:Input
    abstract val excludedPackages: ListProperty<String>

    /**
     * Single files to leave out, as paths relative to the source root with `/`
     * (e.g. `com/enderio/core/common/transfer/TransferAdapters.java`). For shared files a loader cannot compile yet;
     * each one needs a documented reason.
     */
    @get:Input
    abstract val excludedFiles: ListProperty<String>

    /** Print the per-package summary of unshimmed references to the build log. */
    @get:Input
    abstract val logSummary: Property<Boolean>

    /**
     * Optional list of known unshimmed references that do not fail the task (a ratchet while shared code is being
     * decoupled). One `path: name` per line, path relative to the source root with `/`, e.g.
     * `com/enderio/core/common/transfer/TransferAdapters.java: net.neoforged.neoforge.transfer.ResourceHandler`.
     * Text after `#` is a comment. Line numbers are not part of an entry, so edits elsewhere in a file do not break it.
     */
    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val baselineFile: RegularFileProperty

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
        writeSources.convention(true)
        summaryDepth.convention(0)
        logSummary.convention(false)
        excludedPackages.convention(emptyList())
        excludedFiles.convention(emptyList())
    }

    /** Unshimmed references in one package: [files] files with [references] references. */
    data class PackageCount(val packageName: String, val files: Int, val references: Int)

    companion object {
        /**
         * Groups violations (keyed by source-root-relative path with `/`) by package, truncated to [depth] segments
         * (0 or less: full package). Sorted by references, most first, then by name.
         */
        fun summarize(violations: Map<String, List<ShimImportRewriter.Violation>>, depth: Int): List<PackageCount> =
            violations.entries
                .groupBy { (path, _) ->
                    val segments = path.substringBeforeLast('/', "").split('/').filter { it.isNotEmpty() }
                    val kept = if (depth > 0) segments.take(depth) else segments
                    kept.joinToString(".").ifEmpty { "(default package)" }
                }
                .map { (pkg, files) -> PackageCount(pkg, files.size, files.sumOf { it.value.size }) }
                .sortedWith(compareByDescending<PackageCount> { it.references }.thenBy { it.packageName })

        /** Parses a baseline file (see [baselineFile]) into `path: name` keys. */
        fun parseBaseline(text: String): Set<String> =
            text.lineSequence()
                .map { it.substringBefore('#').trim() }
                .filter { it.isNotEmpty() }
                .map { line ->
                    val path = line.substringBefore(':').trim()
                    val name = line.substringAfter(':', "").trim()
                    require(path.isNotEmpty() && name.isNotEmpty()) { "Baseline entry must be 'path: name': $line" }
                    "$path: $name"
                }
                .toSet()

        /** Baseline key of a violation. */
        fun baselineKey(path: String, violation: ShimImportRewriter.Violation): String = "$path: ${violation.name}"

        /** The violations not covered by [baseline], per file. */
        fun newViolations(
            violations: Map<String, List<ShimImportRewriter.Violation>>,
            baseline: Set<String>,
        ): Map<String, List<ShimImportRewriter.Violation>> =
            violations.mapValues { (path, list) -> list.filter { baselineKey(path, it) !in baseline } }
                .filterValues { it.isNotEmpty() }
                .toSortedMap()

        /** Baseline entries that no longer match any violation (fixed references; remove them from the file). */
        fun staleBaselineEntries(
            violations: Map<String, List<ShimImportRewriter.Violation>>,
            baseline: Set<String>,
        ): List<String> {
            val current = violations.flatMap { (path, list) -> list.map { baselineKey(path, it) } }.toSet()
            return baseline.filter { it !in current }.sorted()
        }

        /** Most used unshimmed names, most first. */
        fun topNames(violations: Map<String, List<ShimImportRewriter.Violation>>, limit: Int): List<Pair<String, Int>> =
            violations.values.flatten().groupingBy { it.name.removeSuffix(".*") }.eachCount()
                .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .take(limit).map { it.key to it.value }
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

        val excluded = excludedPackages.get().map { it.trim().replace('.', '/').trimEnd('/') + "/" }
        val excludedFileSet = excludedFiles.get().map { it.trim().trimStart('/') }.toSet()
        val unusedExcludedFiles = excludedFileSet.toMutableSet()
        for (root in sourceDirs.files.filter { it.isDirectory }) {
            root.walkTopDown().filter { it.isFile }.forEach { file ->
                val relative = file.relativeTo(root).invariantSeparatorsPath
                if (excluded.any { relative.startsWith(it) }) return@forEach
                if (relative in excludedFileSet) {
                    unusedExcludedFiles -= relative
                    return@forEach
                }
                val target = File(out, relative)
                val write = writeSources.get()
                if (write) target.parentFile.mkdirs()
                if (!file.name.endsWith(".java")) {
                    if (write) file.copyTo(target, overwrite = true)
                    return@forEach
                }
                files++
                val result = rewriter.rewrite(file.readText())
                if (write) target.writeText(result.text)
                if (result.changed) changedFiles++
                references += result.rewritten
                if (result.violations.isNotEmpty()) violations[relative] = result.violations
            }
        }

        if (unusedExcludedFiles.isNotEmpty()) {
            logger.warn("Excluded files that no longer exist (remove them from excludedFiles):\n" +
                unusedExcludedFiles.sorted().joinToString("\n") { "  $it" })
        }

        val unshimmedReferences = violations.values.sumOf { it.size }
        val summary = summarize(violations, summaryDepth.get())
        val summaryText = buildString {
            appendLine("unshimmed ${fromPrefix.get()} references: $unshimmedReferences in ${violations.size} of $files files")
            appendLine("per package (files / references):")
            summary.forEach { appendLine("  %5d %6d  %s".format(it.files, it.references, it.packageName)) }
            appendLine("most used unshimmed names:")
            topNames(violations, 25).forEach { (name, count) -> appendLine("  %6d  %s".format(count, name)) }
        }

        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        report.writeText(buildString {
            appendLine("java files: $files, rewritten files: $changedFiles, rewritten references: $references")
            appendLine("shim package: ${toPrefix.get()}")
            appendLine("files with unshimmed ${fromPrefix.get()} references: ${violations.size}")
            append(summaryText)
            appendLine("all unshimmed references:")
            violations.forEach { (file, list) -> list.forEach { appendLine("  $file $it") } }
        })

        if (logSummary.get()) {
            logger.lifecycle(summaryText.trimEnd())
            logger.lifecycle("Full list: $report")
        }

        // A baseline file may be shared by tasks checking different prefixes; only this task's entries count.
        val baseline = (baselineFile.orNull?.asFile?.takeIf { it.isFile }?.let { parseBaseline(it.readText()) } ?: emptySet())
            .filter { it.substringAfter(": ").startsWith(fromPrefix.get()) }.toSet()
        val failing = if (baseline.isEmpty()) violations else newViolations(violations, baseline)
        if (baseline.isNotEmpty()) {
            val stale = staleBaselineEntries(violations, baseline)
            if (stale.isNotEmpty()) {
                logger.warn(
                    "${stale.size} baseline entries no longer occur; remove them from ${baselineFile.get().asFile}:\n" +
                        stale.joinToString("\n") { "  $it" }
                )
            }
        }

        if (failing.isNotEmpty() && failOnViolation.get()) {
            val lines = failing.flatMap { (path, list) -> list.map { "  $path $it" } }
            throw GradleException(
                "${failing.size} files use ${fromPrefix.get()} APIs the shim does not cover " +
                    (if (baseline.isEmpty()) "" else "and that are not in the baseline ") +
                    "(move them behind a platform service or extend the shim), see $report:\n" +
                    lines.take(30).joinToString("\n") +
                    (if (lines.size > 30) "\n  ... (${lines.size - 30} more)" else "")
            )
        }
        logger.lifecycle(
            (if (writeSources.get()) "Rewrote" else "Would rewrite") +
                " $references references in $changedFiles of $files files to ${toPrefix.get()}"
        )
    }
}
