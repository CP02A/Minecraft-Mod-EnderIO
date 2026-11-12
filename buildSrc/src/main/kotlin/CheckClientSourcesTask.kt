import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.util.zip.ZipFile

/**
 * Runs [ClientSourceChecker] over Java sources: colours without alpha in GUI draw calls, texture/sprite/model
 * identifiers that do not exist, sprite vs. texture mix-ups. Wired into `check`:
 * ```
 * val checkClientSources = tasks.register<CheckClientSourcesTask>("checkClientSources") {
 *     sourceDirs.from("src/main/java")
 *     resourceDirs.from("src/main/resources", "src/generated/resources")
 *     resourceJars.from(minecraftClientJar)          // vanilla assets, for minecraft:... sprites
 *     defaultNamespace.set("enderio")
 *     reportFile.set(layout.buildDirectory.file("reports/checkClientSources/report.txt"))
 * }
 * ```
 */
abstract class CheckClientSourcesTask : DefaultTask() {

    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDirs: ConfigurableFileCollection

    /** Resource roots (containing `assets/`). Missing directories are ignored. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resourceDirs: ConfigurableFileCollection

    /** Jars whose `assets/` count as existing resources (the Minecraft client jar). Missing files are ignored. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val resourceJars: ConfigurableFileCollection

    @get:Input
    abstract val defaultNamespace: Property<String>

    @get:Input
    abstract val namespaceByQualifier: MapProperty<String, String>

    /** Namespaces to check; default: every namespace found in [resourceDirs] and [resourceJars]. */
    @get:Input
    abstract val checkedNamespaces: ListProperty<String>

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    init {
        group = "verification"
        description = "Checks client sources for alpha-less GUI colours, missing textures/sprites and atlas mix-ups."
        namespaceByQualifier.convention(mapOf("EnderCore" to "endercore", "EnderIO" to "enderio", "EnderIOAPI" to "enderio"))
        checkedNamespaces.convention(emptyList())
    }

    @TaskAction
    fun check() {
        val resources = mutableSetOf<String>()
        for (dir in resourceDirs.files.filter { it.isDirectory }) {
            dir.walkTopDown().filter { it.isFile }.forEach {
                resources += it.relativeTo(dir).invariantSeparatorsPath
            }
        }
        for (jar in resourceJars.files.filter { it.isFile }) {
            ZipFile(jar).use { zip ->
                zip.entries().asSequence().filter { it.name.startsWith("assets/") }.forEach { resources += it.name }
            }
        }
        val namespaces = checkedNamespaces.get().toSet().ifEmpty {
            resources.mapNotNull { it.split('/').getOrNull(1) }.toSet()
        }

        val sources = sourceDirs.files.filter { it.isDirectory }.flatMap { root ->
            root.walkTopDown().filter { it.isFile && it.extension == "java" }.map {
                ClientSourceChecker.SourceFile(it.relativeTo(root).invariantSeparatorsPath, it.readText())
            }.toList()
        }

        val checker = ClientSourceChecker(defaultNamespace.get(), namespaceByQualifier.get(), resources, namespaces)
        val problems = checker.check(sources)

        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        report.writeText(
            buildString {
                appendLine("Client source check: ${sources.size} files, ${problems.size} problems")
                problems.forEach { appendLine(it) }
            },
        )
        if (problems.isNotEmpty()) {
            throw GradleException(
                "Client source check found ${problems.size} problems (report: ${report.path}):\n" +
                    problems.joinToString("\n") { "  $it" } +
                    "\nAdd `// ${ClientSourceChecker.IGNORE_MARKER}` to a line that is intentionally different.",
            )
        }
    }
}
