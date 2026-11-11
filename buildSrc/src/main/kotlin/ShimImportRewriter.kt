/**
 * Rewrites references to a loader API (by default `net.neoforged.*`) in Java source to a mod-specific shim package
 * (isolation rule 1), see `docs/fabric-port-plan.md`.
 *
 * Every qualified name that starts with [fromPrefix] is matched against two lists, longest entry wins:
 *
 * - [shimmed]: the name is rewritten, `net.neoforged.X` becomes `<toPrefix>.X`. The shim must provide the class.
 * - [passthrough]: the name is kept as it is, because another mod provides the real class on the target loader
 *   (e.g. Forge Config API Port provides `net.neoforged.neoforge.common.ModConfigSpec` on Fabric).
 *
 * A name that matches neither list is a [Violation]: the shared source uses an API the shim does not cover. This is
 * what keeps the shim narrow; the fix is to move that code behind a platform service, not to grow the list blindly.
 *
 * Entries are dotted packages or classes. An entry matches a name equal to it or starting with it plus `.`, so
 * `net.neoforged.neoforge.common.Tags` also covers `net.neoforged.neoforge.common.Tags.Items.INGOTS`. A wildcard
 * import (`import net.neoforged.bus.api.*;`) only matches an entry that covers the whole package.
 *
 * Only code is rewritten: string and character literals, text blocks and comments are left alone, so mixin target
 * strings or documentation that mention NeoForge are not changed.
 */
class ShimImportRewriter(
    val fromPrefix: String = "net.neoforged",
    val toPrefix: String,
    val shimmed: List<String>,
    val passthrough: List<String> = emptyList(),
) {
    data class Violation(val line: Int, val name: String) {
        override fun toString() = "line $line: $name"
    }

    data class Result(val text: String, val rewritten: Int, val violations: List<Violation>) {
        val changed: Boolean get() = rewritten > 0
    }

    private enum class Kind { SHIM, PASSTHROUGH }

    private val entries: List<Pair<String, Kind>> =
        (shimmed.map { it.trim().removeSuffix(".*").trimEnd('.') to Kind.SHIM } +
            passthrough.map { it.trim().removeSuffix(".*").trimEnd('.') to Kind.PASSTHROUGH })
            .onEach { (entry, _) ->
                require(entry == fromPrefix || entry.startsWith("$fromPrefix.")) {
                    "Entry '$entry' is not inside '$fromPrefix'"
                }
            }
            .sortedByDescending { it.first.length }

    private val namePattern = Regex(
        "(?<![\\w$.])" + Regex.escape(fromPrefix) + "(?![\\w$])(?:\\.[A-Za-z_$][\\w$]*)*(?:\\.\\*)?"
    )

    fun rewrite(source: String): Result {
        val out = StringBuilder(source.length + 256)
        val violations = mutableListOf<Violation>()
        var rewritten = 0

        for (segment in segments(source)) {
            val text = source.substring(segment.start, segment.end)
            if (!segment.code) {
                out.append(text)
                continue
            }
            var last = 0
            for (match in namePattern.findAll(text)) {
                out.append(text, last, match.range.first)
                last = match.range.last + 1
                val name = match.value
                val wildcard = name.endsWith(".*")
                val qualified = name.removeSuffix(".*")
                when (classify(qualified, wildcard)) {
                    Kind.SHIM -> {
                        out.append(toPrefix).append(name.substring(fromPrefix.length))
                        rewritten++
                    }
                    Kind.PASSTHROUGH -> out.append(name)
                    null -> {
                        out.append(name)
                        violations += Violation(lineOf(source, segment.start + match.range.first), name)
                    }
                }
            }
            out.append(text, last, text.length)
        }
        return Result(out.toString(), rewritten, violations)
    }

    private fun classify(name: String, wildcard: Boolean): Kind? {
        // A wildcard import pulls in a whole package, so the entry must cover that package (be it or a parent).
        return entries.firstOrNull { (entry, _) -> name == entry || name.startsWith("$entry.") }?.second
            ?.takeIf { !wildcard || entries.none { (e, k) -> k != it && e.startsWith("$name.") } }
    }

    private fun lineOf(source: String, offset: Int): Int {
        var line = 1
        for (i in 0 until offset) if (source[i] == '\n') line++
        return line
    }

    private data class Segment(val start: Int, val end: Int, val code: Boolean)

    /** Splits Java source into code and non-code (comments, string/char literals, text blocks) segments. */
    private fun segments(s: String): List<Segment> {
        val result = mutableListOf<Segment>()
        var i = 0
        var codeStart = 0
        fun literal(start: Int, end: Int) {
            if (start > codeStart) result += Segment(codeStart, start, true)
            result += Segment(start, end, false)
            codeStart = end
        }
        while (i < s.length) {
            val c = s[i]
            when {
                c == '/' && i + 1 < s.length && s[i + 1] == '/' -> {
                    val end = s.indexOf('\n', i).let { if (it < 0) s.length else it }
                    literal(i, end); i = end
                }
                c == '/' && i + 1 < s.length && s[i + 1] == '*' -> {
                    val end = s.indexOf("*/", i + 2).let { if (it < 0) s.length else it + 2 }
                    literal(i, end); i = end
                }
                s.startsWith("\"\"\"", i) -> {
                    var j = i + 3
                    while (j < s.length && !s.startsWith("\"\"\"", j)) j += if (s[j] == '\\') 2 else 1
                    val end = minOf(j + 3, s.length)
                    literal(i, end); i = end
                }
                c == '"' || c == '\'' -> {
                    var j = i + 1
                    while (j < s.length && s[j] != c && s[j] != '\n') j += if (s[j] == '\\') 2 else 1
                    val end = minOf(j + 1, s.length)
                    literal(i, end); i = end
                }
                else -> i++
            }
        }
        if (codeStart < s.length) result += Segment(codeStart, s.length, true)
        return result
    }
}
