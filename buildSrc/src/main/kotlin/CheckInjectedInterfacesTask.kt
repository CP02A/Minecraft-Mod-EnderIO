import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

/**
 * Isolation rules 4 and 5: fails if the Fabric jar adds members to foreign classes (injected interfaces, mixins)
 * that are not mod-prefixed or explicitly allowed, or that clash with members Fabric API or another reference mod adds.
 * See [InjectedInterfaceChecker] for the exact rules.
 *
 * Meant for the Fabric project, wired into `check` from its first commit:
 * ```
 * val checkInjectedInterfaces = tasks.register<CheckInjectedInterfacesTask>("checkInjectedInterfaces") {
 *     modJars.from(tasks.named("remapJar"))  // or `jar` (26.x is unobfuscated)
 *     referenceJars.from(configurations.named("injectedInterfaceReferences")) // Fabric API, FFAPI/Connector, MineColonies...
 *     memberPrefix.set("enderio$")
 *     allowedMembers.addAll(...) // exact NeoForge signatures, each one justified in docs/fabric-port-plan.md
 *     reportFile.set(layout.buildDirectory.file("reports/checkInjectedInterfaces/report.txt"))
 * }
 * tasks.check { dependsOn(checkInjectedInterfaces) }
 * ```
 */
abstract class CheckInjectedInterfacesTask : DefaultTask() {

    /** The mod's own jars (one per mod id, e.g. endercore and enderio). */
    @get:Classpath
    abstract val modJars: ConfigurableFileCollection

    /** Jars whose contributions must not clash with ours: Fabric API, other NeoForge shims, popular mods. */
    @get:Classpath
    abstract val referenceJars: ConfigurableFileCollection

    @get:Input
    abstract val memberPrefix: Property<String>

    /** `target#name` or `target#name(argdesc)`, e.g. `net.minecraft.world.item.Item#onItemUseFirst`. */
    @get:Input
    abstract val allowedMembers: ListProperty<String>

    /** See [InjectedInterfaceChecker.checkNestedModJars]. */
    @get:Input
    abstract val checkNestedModJars: Property<Boolean>

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    init {
        group = "verification"
        description = "Checks members injected into foreign classes for prefixes and clashes (isolation rule 4)."
        allowedMembers.convention(emptyList())
        checkNestedModJars.convention(true)
    }

    @TaskAction
    fun check() {
        val checker = InjectedInterfaceChecker(memberPrefix.get(), allowedMembers.get(), checkNestedModJars.get())
        val problems = checker.check(modJars.files.filter { it.isFile }, referenceJars.files.filter { it.isFile })

        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        report.writeText(buildString {
            appendLine("mod jars: ${modJars.files.joinToString { it.name }}")
            appendLine("reference jars: ${referenceJars.files.size}")
            appendLine("problems: ${problems.size}")
            problems.forEach { appendLine("  $it") }
        })

        if (problems.isNotEmpty()) {
            throw GradleException(
                "${problems.size} injected member problems (isolation rules 4/5), see $report:\n" +
                    problems.take(30).joinToString("\n") { "  $it" } +
                    (if (problems.size > 30) "\n  ... (${problems.size - 30} more)" else "")
            )
        }
        logger.lifecycle("Injected members OK (${modJars.files.size} mod jars, ${referenceJars.files.size} reference jars)")
    }
}
