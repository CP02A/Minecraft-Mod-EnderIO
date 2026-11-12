/**
 * Reads the log of a launch smoke test (a dedicated server started together with other mods and stopped right away,
 * isolation rule 8) and sorts its entries into problems (fail the check) and findings (reported only).
 *
 * An entry is a header line (`[time] [thread/LEVEL] ...`, the Fabric/Loom and NeoForge/MDG log layouts) plus the
 * lines that follow it until the next header (stack traces). An entry "involves us" if it mentions one of [ownIds]
 * (mod ids, packages, mixin config names), also in its stack trace.
 *
 * Problems:
 * - the server never reached [startedMarker] (crash, hang, missing dependency);
 * - a crash report or an uncaught exception, whoever caused it;
 * - an ERROR/FATAL entry that involves us;
 * - a WARN entry that involves us and is about mixins, duplicates or registry ids (a mixin that did not apply, a
 *   conflicting injection, a duplicate class, package or registry entry).
 *
 * Findings: every other ERROR/FATAL entry and every other mixin/duplicate/registry WARN entry (other mods' own
 * problems; listed so a human can judge them).
 */
object LaunchLogChecker {

    data class Result(val started: Boolean, val problems: List<String>, val findings: List<String>, val entries: Int)

    private val HEADER = Regex("""^\[[^\]]*\] \[[^\]]*/(TRACE|DEBUG|INFO|WARN|WARNING|ERROR|FATAL)\]""")
    private val INTERESTING_WARN = Regex(
        """(?i)mixin|inject|duplicate|already registered|already exists|registry|conflict|overwrit|redirect|split package""")
    private val CRASH = listOf("---- Minecraft Crash Report ----", "Exception in thread \"main\"", "Failed to start the minecraft server")

    fun check(lines: List<String>, ownIds: List<String>, startedMarker: String): Result {
        val own = ownIds.map { Regex("""(?i)(^|[^a-z0-9_])${Regex.escape(it)}([^a-z0-9_]|$)""") }
        val problems = mutableListOf<String>()
        val findings = mutableListOf<String>()
        var started = false
        var entries = 0

        val entryLines = mutableListOf<String>()
        var level: String? = null

        fun flush() {
            if (entryLines.isEmpty()) return
            entries++
            val text = entryLines.joinToString("\n")
            val shown = entryLines.take(12).joinToString("\n") + if (entryLines.size > 12) "\n    ... (${entryLines.size - 12} more lines)" else ""
            val involvesUs = own.any { it.containsMatchIn(text) }
            when {
                CRASH.any { text.contains(it) } -> problems += shown
                level == "ERROR" || level == "FATAL" -> if (involvesUs) problems += shown else findings += shown
                (level == "WARN" || level == "WARNING") && INTERESTING_WARN.containsMatchIn(entryLines[0]) ->
                    if (involvesUs) problems += shown else findings += shown
            }
            entryLines.clear()
        }

        for (line in lines) {
            if (line.contains(startedMarker)) started = true
            val header = HEADER.find(line)
            if (header != null) {
                flush()
                level = header.groupValues[1]
                entryLines += line
            } else if (entryLines.isNotEmpty()) {
                entryLines += line
            } else if (CRASH.any { line.contains(it) }) {
                problems += line
            }
        }
        flush()

        if (!started) {
            problems.add(0, "The server did not reach \"$startedMarker\" (crash, hang or missing dependency; see the log).")
        }
        return Result(started, problems, findings, entries)
    }
}
