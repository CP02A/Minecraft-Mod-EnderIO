import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.util.zip.ZipFile

/**
 * Fails if a jar contains classes outside the mod's own packages (isolation rule 8).
 *
 * Only top-level `.class` entries are checked. Libraries bundled on purpose as nested jars (Jar-in-Jar under
 * `META-INF/jarjar/`, Fabric's `META-INF/jars/`) are jar entries, not classes, so they pass; shading a library or a
 * shim into a foreign package (`net.neoforged.*`, `net.fabricmc.*`, ...) does not. Multi-release entries
 * (`META-INF/versions/<n>/`) are checked against the same packages.
 */
abstract class CheckJarPackagesTask : DefaultTask() {

    /** The jar to check. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val jarFile: RegularFileProperty

    /** Allowed package prefixes, dotted (e.g. `com.enderio.core`). A class is allowed if its package is or is inside one. */
    @get:Input
    abstract val allowedPackages: ListProperty<String>

    /** Exact class entries that are allowed anyway (e.g. `module-info.class`). */
    @get:Input
    abstract val allowedEntries: ListProperty<String>

    /**
     * Also check nested jars (`META-INF/jars/`, `META-INF/jarjar/`): each must start with one of [allowedNestedJars].
     * Off by default (the NeoForge jars bundle what their build declares).
     */
    @get:Input
    abstract val checkNestedJars: Property<Boolean>

    /** Allowed nested jar entry prefixes, e.g. `META-INF/jars/energy-` (only with [checkNestedJars]). */
    @get:Input
    abstract val allowedNestedJars: ListProperty<String>

    /** Report written on every run, also makes the task cacheable / up-to-date. */
    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    init {
        group = "verification"
        description = "Checks that the jar only contains classes in the mod's own packages."
        allowedEntries.convention(listOf("module-info.class"))
        checkNestedJars.convention(false)
        allowedNestedJars.convention(emptyList())
    }

    @TaskAction
    fun check() {
        val prefixes = allowedPackages.get().map { it.trim('.').replace('.', '/') + "/" }
        val exact = allowedEntries.get().toSet()
        val violations = mutableListOf<String>()
        val nested = mutableListOf<String>()
        val nestedViolations = mutableListOf<String>()
        var classes = 0

        ZipFile(jarFile.get().asFile).use { zip ->
            for (entry in zip.entries()) {
                if (!entry.isDirectory && entry.name.endsWith(".jar")
                    && (entry.name.startsWith("META-INF/jars/") || entry.name.startsWith("META-INF/jarjar/"))
                ) {
                    nested += entry.name
                    if (checkNestedJars.get() && allowedNestedJars.get().none { entry.name.startsWith(it) }) {
                        nestedViolations += entry.name
                    }
                }
                if (entry.isDirectory || !entry.name.endsWith(".class")) continue
                val name = entry.name.replace(Regex("^META-INF/versions/\\d+/"), "")
                classes++
                if (name in exact) continue
                if (prefixes.none { name.startsWith(it) }) violations += entry.name
            }
        }

        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        report.writeText(buildString {
            appendLine("jar: ${jarFile.get().asFile}")
            appendLine("allowed packages: ${allowedPackages.get()}")
            appendLine("classes checked: $classes")
            appendLine("violations: ${violations.size}")
            violations.forEach { appendLine("  $it") }
            appendLine("nested jars: ${nested.size}")
            nested.forEach { appendLine("  $it") }
            if (checkNestedJars.get()) {
                appendLine("allowed nested jars: ${allowedNestedJars.get()}")
                appendLine("undeclared nested jars: ${nestedViolations.size}")
                nestedViolations.forEach { appendLine("  $it") }
            }
        })

        if (nestedViolations.isNotEmpty()) {
            throw GradleException(
                "${jarFile.get().asFile.name} bundles nested jars that are not declared in allowedNestedJars " +
                    "${allowedNestedJars.get()}:\n" + nestedViolations.joinToString("\n") { "  $it" }
            )
        }

        if (violations.isNotEmpty()) {
            val packages = violations.map { it.substringBeforeLast('/', "<default package>").replace('/', '.') }.distinct().sorted()
            throw GradleException(
                "${jarFile.get().asFile.name} contains ${violations.size} classes outside ${allowedPackages.get()}:\n" +
                    packages.take(30).joinToString("\n") { "  $it" } +
                    (if (packages.size > 30) "\n  ... (${packages.size - 30} more, see $report)" else "")
            )
        }

        logger.lifecycle(
            "${jarFile.get().asFile.name}: $classes classes, all inside ${allowedPackages.get()}" +
                (if (nested.isEmpty()) "" else "; nested jars: ${nested.joinToString { it.substringAfterLast('/') }}")
        )
    }
}
