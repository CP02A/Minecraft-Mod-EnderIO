/**
 * Static checks for 26.x client pitfalls in Java sources (see [CheckClientSourcesTask] and `docs/testing.md`):
 *
 * - **Colours without alpha** passed to GUI draw calls (`text`, `fill`, `blitSprite(..., color)`, ...). 26.x colours
 *   are ARGB and text with alpha 0 is skipped, so `0x404040` draws nothing. Checks int literals, `static final int`
 *   constants with a literal value (anywhere in the scanned sources) and `ChatFormatting`/`DyeColor` RGB getters
 *   passed directly.
 * - **Missing textures and sprites**: identifier literals (`EnderIO.rl("...")`, `Identifier.fromNamespaceAndPath`,
 *   `withDefaultNamespace`, `parse`) that look like textures (`*.png`), GUI sprites (`icon/`, `buttons/`, ...) or
 *   block/item atlas sprites and models (`block/`, `item/`) must exist in the given resource roots or jars.
 * - **Sprite vs. texture mix-ups**: `blitSprite` gets a texture path (`textures/...png`) or `blit` gets a sprite id.
 *
 * Plain text processing, no Java parser: comments are blanked out (line numbers stay), call arguments are split at
 * top-level commas. A line containing `client-check: ignore` is skipped.
 */
class ClientSourceChecker(
    /** Namespace for `rl("...")`/`loc("...")` without a known qualifier. */
    private val defaultNamespace: String,
    /** Qualifier of `rl`/`loc` to namespace, e.g. `EnderCore` -> `endercore`. */
    private val namespaceByQualifier: Map<String, String>,
    /** Every resource path that exists, `assets/<ns>/<path>`. */
    private val resources: Set<String>,
    /** Namespaces whose resources are all in [resources]; identifiers in other namespaces are not checked. */
    private val checkedNamespaces: Set<String>,
) {

    data class Problem(val file: String, val line: Int, val kind: String, val message: String) {
        override fun toString() = "$file:$line: [$kind] $message"
    }

    data class SourceFile(val path: String, val text: String)

    private data class Ident(val namespace: String, val path: String)

    private class Parsed(val file: SourceFile, val code: String, val lines: List<String>) {
        private val lineStarts: IntArray = run {
            val starts = mutableListOf(0)
            code.forEachIndexed { i, c -> if (c == '\n') starts.add(i + 1) }
            starts.toIntArray()
        }

        fun lineOf(offset: Int): Int {
            var idx = lineStarts.binarySearch(offset)
            if (idx < 0) idx = -idx - 2
            return idx + 1
        }

        fun ignored(line: Int) = lines.getOrNull(line - 1)?.contains(IGNORE_MARKER) == true
    }

    fun check(files: List<SourceFile>): List<Problem> {
        val parsed = files.map { Parsed(it, stripComments(it.text), it.text.lines()) }

        // Constants visible to all files: simple name and Class.NAME.
        val intConstants = mutableMapOf<String, MutableMap<String, Long>>() // file -> name -> value
        val globalInts = mutableMapOf<String, Long?>() // name -> value, null when ambiguous
        val identConstants = mutableMapOf<String, MutableMap<String, Ident>>()
        val globalIdents = mutableMapOf<String, Ident?>()
        for (p in parsed) {
            val className = p.file.path.substringAfterLast('/').substringAfterLast('\\').removeSuffix(".java")
            for (m in INT_CONSTANT.findAll(p.code)) {
                val value = parseIntLiteral(m.groupValues[2]) ?: continue
                val name = m.groupValues[1]
                intConstants.getOrPut(p.file.path) { mutableMapOf() }[name] = value
                putGlobal(globalInts, name, value)
                putGlobal(globalInts, "$className.$name", value)
            }
            for (m in IDENT_CONSTANT.findAll(p.code)) {
                val ident = identOf(m.groupValues[2], p) ?: continue
                val name = m.groupValues[1]
                identConstants.getOrPut(p.file.path) { mutableMapOf() }[name] = ident
                putGlobal(globalIdents, name, ident)
                putGlobal(globalIdents, "$className.$name", ident)
            }
        }

        val problems = mutableListOf<Problem>()
        for (p in parsed) {
            val localInts = intConstants[p.file.path].orEmpty()
            val localIdents = identConstants[p.file.path].orEmpty()
            checkColours(p, problems) { name -> localInts[name] ?: globalInts[name] }
            checkIdentifiers(p, problems)
            checkSpriteUsage(p, problems) { expr ->
                identOf(expr, p) ?: localIdents[expr] ?: globalIdents[expr]
            }
        }
        return problems.distinct().sortedWith(compareBy({ it.file }, { it.line }))
    }

    // region Colours

    private fun checkColours(p: Parsed, problems: MutableList<Problem>, constant: (String) -> Long?) {
        for (m in CALL.findAll(p.code)) {
            val method = m.groupValues[1]
            val table = COLOUR_ARGS[method] ?: continue
            val args = splitArgs(p.code, m.range.last) ?: continue
            val indices = table[args.size] ?: continue
            val line = p.lineOf(m.range.first)
            if (p.ignored(line)) continue
            for (index in indices) {
                val expr = unwrap(args[index])
                val problem = colourProblem(expr, constant)
                if (problem != null) {
                    problems += Problem(p.file.path, line, "colour", "$method(...) colour `${args[index].trim()}` $problem")
                    continue
                }
                // A variable: check every literal assigned to it in this file (`int colour = 0x80FF20; ... colour = ...`).
                if (SIMPLE_NAME.matches(expr) && constant(expr) == null) {
                    for (assignment in Regex("""(?<![\w.])${Regex.escape(expr)}\s*=(?!=)\s*([^;]+?)\s*;""").findAll(p.code)) {
                        val assigned = unwrap(assignment.groupValues[1])
                        val assignedProblem = colourProblem(assigned, constant) ?: continue
                        val assignmentLine = p.lineOf(assignment.range.first)
                        if (p.ignored(assignmentLine)) continue
                        problems += Problem(
                            p.file.path, assignmentLine, "colour",
                            "`$expr = $assigned`, used as $method(...) colour on line $line, $assignedProblem",
                        )
                    }
                }
            }
        }
    }

    private fun colourProblem(expr: String, constant: (String) -> Long?): String? {
        TERNARY.matchEntire(expr)?.let { m ->
            return colourProblem(unwrap(m.groupValues[1]), constant) ?: colourProblem(unwrap(m.groupValues[2]), constant)
        }
        if (RGB_GETTER.containsMatchIn(expr) && !OPAQUE_MARKERS.any { expr.contains(it) }) {
            return "is RGB without alpha (wrap it in ARGB.opaque)"
        }
        val value = parseIntLiteral(expr) ?: (if (NAME.matches(expr)) constant(expr) else null) ?: return null
        val alpha = (value ushr 24) and 0xFF
        return if (alpha == 0L) "has alpha 0 and is not drawn in 26.x (use 0xFF${"%06X".format(value and 0xFFFFFF)})" else null
    }

    // endregion

    // region Identifiers

    private fun checkIdentifiers(p: Parsed, problems: MutableList<Problem>) {
        for ((offset, ident) in identifierLiterals(p)) {
            val line = p.lineOf(offset)
            if (p.ignored(line) || ident.namespace !in checkedNamespaces) continue
            val candidates = candidatesFor(ident) ?: continue
            if (candidates.none { it in resources }) {
                problems += Problem(
                    p.file.path, line, "resource",
                    "${ident.namespace}:${ident.path} not found (looked for ${candidates.joinToString(", ")})",
                )
            }
        }
    }

    /** Resource files one of which must exist for [ident], or null if the identifier is not a resource reference. */
    private fun candidatesFor(ident: Ident): List<String>? {
        val base = "assets/${ident.namespace}/"
        val path = ident.path
        return when {
            path.startsWith("textures/") && path.contains('.') -> listOf(base + path)
            GUI_SPRITE_PREFIXES.any { path.startsWith(it) } -> listOf("${base}textures/gui/sprites/$path.png")
            ATLAS_PREFIXES.any { path.startsWith(it) } && !path.endsWith("/") ->
                listOf("${base}textures/$path.png", "${base}models/$path.json")
            else -> null
        }
    }

    private fun identifierLiterals(p: Parsed): List<Pair<Int, Ident>> {
        val result = mutableListOf<Pair<Int, Ident>>()
        for (m in IDENT_FACTORY.findAll(p.code)) {
            val ident = identOf(m.value, p) ?: continue
            result += m.range.first to ident
        }
        return result
    }

    /** Resolves an identifier factory call with literal arguments, e.g. `EnderIO.rl("icon/back")`. */
    private fun identOf(expr: String, p: Parsed): Ident? {
        val m = IDENT_FACTORY.matchEntire(expr.trim()) ?: return null
        val (qualifier, method, first, second) = m.destructured
        val identifierClass = qualifier.isEmpty() || qualifier.endsWith("Identifier.") || qualifier.endsWith("ResourceLocation.")
        if (method != "rl" && method != "loc" && !identifierClass) return null
        return when (method) {
            "rl", "loc" -> {
                val ns = namespaceByQualifier[qualifier.substringAfterLast('.')] ?: defaultNamespace
                Ident(ns, first)
            }
            "fromNamespaceAndPath" -> Ident(first, second)
            "withDefaultNamespace" -> Ident("minecraft", first)
            "parse", "tryParse" ->
                if (first.contains(':')) Ident(first.substringBefore(':'), first.substringAfter(':')) else Ident("minecraft", first)
            else -> null
        }
    }

    private fun checkSpriteUsage(p: Parsed, problems: MutableList<Problem>, resolve: (String) -> Ident?) {
        for (m in SPRITE_CALL.findAll(p.code)) {
            val method = m.groupValues[1]
            val args = splitArgs(p.code, m.range.last) ?: continue
            // Which arguments are sprite ids (true) or texture paths (false).
            val expectations: List<Pair<Int, Boolean>> = when (method) {
                "blitSprite" -> if (args.size >= 3 && args[0].contains("RenderPipelines")) listOf(1 to true) else emptyList()
                "blit" -> if (args.size >= 3 && args[0].contains("RenderPipelines")) listOf(1 to false) else emptyList()
                "WidgetSprites" -> args.indices.map { it to true }
                // JEI IGuiHelper#createDrawable(texture, u, v, width, height)
                "createDrawable" -> if (args.size == 5) listOf(0 to false) else emptyList()
                else -> emptyList()
            }
            val line = p.lineOf(m.range.first)
            if (expectations.isEmpty() || p.ignored(line)) continue
            for ((index, sprite) in expectations) {
                val ident = resolve(args[index].trim()) ?: continue
                val isTexture = ident.path.startsWith("textures/") || ident.path.endsWith(".png")
                if (sprite && isTexture) {
                    problems += Problem(
                        p.file.path, line, "atlas",
                        "$method(...) gets texture path ${ident.namespace}:${ident.path}; GUI sprites are ids below textures/gui/sprites without extension",
                    )
                } else if (!sprite && !isTexture) {
                    problems += Problem(
                        p.file.path, line, "atlas",
                        "$method(...) gets sprite id ${ident.namespace}:${ident.path}; it needs a textures/...png path (or use blitSprite)",
                    )
                }
            }
        }
    }

    // endregion

    companion object {
        const val IGNORE_MARKER = "client-check: ignore"

        /** method name -> argument count -> indices of colour arguments ([net.minecraft.client.gui.GuiGraphicsExtractor]). */
        val COLOUR_ARGS: Map<String, Map<Int, List<Int>>> = mapOf(
            "text" to mapOf(5 to listOf(4), 6 to listOf(4)),
            "centeredText" to mapOf(5 to listOf(4)),
            "textWithWordWrap" to mapOf(6 to listOf(5), 7 to listOf(5)),
            "textWithBackdrop" to mapOf(6 to listOf(5)),
            "fill" to mapOf(5 to listOf(4), 6 to listOf(5)),
            "fillGradient" to mapOf(6 to listOf(4, 5)),
            "horizontalLine" to mapOf(4 to listOf(3)),
            "verticalLine" to mapOf(4 to listOf(3)),
            "outline" to mapOf(5 to listOf(4)),
            "blit" to mapOf(11 to listOf(10), 13 to listOf(12)),
            "blitSprite" to mapOf(7 to listOf(6), 11 to listOf(10)),
            // SubmitNodeCollector#submitText(pose, x, y, text, shadow, mode, light, color, background, outline)
            "submitText" to mapOf(10 to listOf(7)),
            // endercore ItemBarRenderer.renderBar(graphics, ratio, x, y, blitOffset, color)
            "renderBar" to mapOf(6 to listOf(5)),
        )

        val GUI_SPRITE_PREFIXES = listOf(
            "icon/", "buttons/", "widget/", "screen/", "container/", "hud/", "conduit_icon/", "tooltip/",
            "notification/", "recipe_book/", "advancements/", "statistics/", "popup/", "spectator/", "toast/",
            "server_list/", "transferable_list/", "world_list/", "player_list/", "social_interactions/",
        )
        val ATLAS_PREFIXES = listOf("block/", "item/")

        private val CALL = Regex("""\.\s*(\w+)\s*\(""")
        private val SPRITE_CALL = Regex("""(?:\.\s*|new\s+)(blitSprite|blit|WidgetSprites|createDrawable)\s*\(""")
        private val NAME = Regex("""[A-Za-z_][\w]*(\.[A-Za-z_][\w]*)*""")
        private val SIMPLE_NAME = Regex("""[A-Za-z_][\w]*""")
        private val TERNARY = Regex("""[^?]+\?\s*([^?:]+?)\s*:\s*([^?:]+)""")
        private val INT_CONSTANT = Regex("""static\s+final\s+int\s+(\w+)\s*=\s*([-\w]+)\s*;""")
        private val IDENT_CONSTANT = Regex("""static\s+final\s+(?:Identifier|ResourceLocation)\s+(\w+)\s*=\s*([^;]+?)\s*;""")
        private val IDENT_FACTORY = Regex(
            """((?:[A-Za-z_][\w]*\.)*)(rl|loc|fromNamespaceAndPath|withDefaultNamespace|parse|tryParse)\(\s*"([^"]*)"\s*(?:,\s*"([^"]*)"\s*)?\)""",
        )
        private val RGB_GETTER = Regex("""(ChatFormatting\.\w+\.getColor\(\)|\.getTextColor\(\)|\.getFireworkColor\(\))""")
        private val OPAQUE_MARKERS = listOf("opaque", "0xFF000000", "0xff000000", "ARGB.color")

        private fun <V> putGlobal(map: MutableMap<String, V?>, key: String, value: V) {
            if (!map.containsKey(key)) map[key] = value else if (map[key] != value) map[key] = null
        }

        /** Parses a Java int literal (decimal, hex, binary, underscores, optional cast/sign); null if it is none. */
        fun parseIntLiteral(raw: String): Long? {
            var s = raw.trim().replace("_", "")
            s = s.removeSuffix("L").removeSuffix("l")
            val negative = s.startsWith("-")
            if (negative) s = s.substring(1).trim()
            val value = when {
                s.startsWith("0x") || s.startsWith("0X") -> s.substring(2).takeIf { it.isNotEmpty() && it.all { c -> c.isLetterOrDigit() } }?.toLongOrNull(16)
                s.startsWith("0b") || s.startsWith("0B") -> s.substring(2).toLongOrNull(2)
                s.isNotEmpty() && s.all { it.isDigit() } -> s.toLongOrNull()
                else -> null
            } ?: return null
            return (if (negative) -value else value) and 0xFFFFFFFFL
        }

        /** Removes casts and parentheses around an expression: `((int) 0xFF00)` -> `0xFF00`. */
        fun unwrap(expr: String): String {
            var s = expr.trim()
            while (true) {
                val next = when {
                    s.startsWith("(int)") -> s.removePrefix("(int)").trim()
                    s.startsWith("(") && s.endsWith(")") && matchingParen(s, 0) == s.length - 1 -> s.substring(1, s.length - 1).trim()
                    else -> return s
                }
                s = next
            }
        }

        private fun matchingParen(s: String, open: Int): Int {
            var depth = 0
            for (i in open until s.length) {
                when (s[i]) {
                    '(' -> depth++
                    ')' -> if (--depth == 0) return i
                }
            }
            return -1
        }

        /** Splits the arguments of the call whose `(` is at [open]; null if unbalanced. */
        fun splitArgs(code: String, open: Int): List<String>? {
            val args = mutableListOf<String>()
            var depth = 0
            var start = open + 1
            var i = open
            while (i < code.length) {
                when (val c = code[i]) {
                    '"', '\'' -> {
                        i = skipLiteral(code, i, c)
                        continue
                    }
                    '(', '[', '{' -> depth++
                    ')', ']', '}' -> {
                        depth--
                        if (depth == 0) {
                            val last = code.substring(start, i)
                            if (last.isNotBlank() || args.isNotEmpty()) args += last
                            return args
                        }
                    }
                    ',' -> if (depth == 1) {
                        args += code.substring(start, i)
                        start = i + 1
                    }
                }
                i++
            }
            return null
        }

        private fun skipLiteral(code: String, start: Int, quote: Char): Int {
            if (quote == '"' && code.startsWith("\"\"\"", start)) {
                val end = code.indexOf("\"\"\"", start + 3)
                return if (end < 0) code.length else end + 3
            }
            var i = start + 1
            while (i < code.length) {
                when (code[i]) {
                    '\\' -> i++
                    quote -> return i + 1
                }
                i++
            }
            return code.length
        }

        /** Replaces comments with spaces (newlines kept), leaving string literals alone. */
        fun stripComments(text: String): String {
            val out = StringBuilder(text.length)
            var i = 0
            while (i < text.length) {
                val c = text[i]
                when {
                    c == '"' || c == '\'' -> {
                        val end = skipLiteral(text, i, c)
                        out.append(text, i, end)
                        i = end
                    }
                    text.startsWith("//", i) -> {
                        while (i < text.length && text[i] != '\n') {
                            out.append(' ')
                            i++
                        }
                    }
                    text.startsWith("/*", i) -> {
                        val end = text.indexOf("*/", i + 2).let { if (it < 0) text.length else it + 2 }
                        for (j in i until end) out.append(if (text[j] == '\n') '\n' else ' ')
                        i = end
                    }
                    else -> {
                        out.append(c)
                        i++
                    }
                }
            }
            return out.toString()
        }
    }
}
