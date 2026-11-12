import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Checks the log of a compat launch smoke test (isolation rule 8, [LaunchLogChecker]): fails on a crash, a server
 * that did not start, or an error, mixin, duplicate or registry warning that involves Ender IO. Other mods' errors and
 * warnings are listed in the report only.
 */
@DisableCachingByDefault(because = "Reads the log of the run that just finished")
abstract class CheckLaunchLogTask : DefaultTask() {

    /** The run's `logs/latest.log`. Not an @InputFile: the task must run after every launch. */
    @get:Internal
    abstract val logFile: RegularFileProperty

    /** Mod ids, packages and mixin config names that make an entry "ours". */
    @get:Input
    abstract val ownIds: ListProperty<String>

    /** A log line the server prints once it has started. */
    @get:Input
    abstract val startedMarker: Property<String>

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    init {
        group = "verification"
        description = "Checks a compat launch log for crashes, Ender IO errors and mixin, duplicate or registry warnings."
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun check() {
        val log = logFile.get().asFile
        if (!log.isFile) {
            throw GradleException("No launch log at $log (did the run start?)")
        }
        val result = LaunchLogChecker.check(log.readLines(), ownIds.get(), startedMarker.get())
        val report = buildString {
            appendLine("Log: $log")
            appendLine("Entries: ${result.entries}, started: ${result.started}")
            appendLine()
            appendLine("PROBLEMS (${result.problems.size}): errors or mixin/duplicate/registry warnings that involve ${ownIds.get()}")
            result.problems.forEach { appendLine(it); appendLine() }
            appendLine("FINDINGS (${result.findings.size}): other mods' errors and mixin/duplicate/registry warnings")
            result.findings.forEach { appendLine(it); appendLine() }
        }
        val out = reportFile.get().asFile
        out.parentFile.mkdirs()
        out.writeText(report)
        logger.lifecycle("Launch log: ${result.problems.size} problem(s), ${result.findings.size} finding(s) from other mods. Report: $out")
        if (result.problems.isNotEmpty()) {
            throw GradleException("Compat launch failed:\n" + result.problems.take(10).joinToString("\n\n") + "\n\nReport: $out")
        }
    }
}
