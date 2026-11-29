package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.File
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the Redesign B colours equal in three places (AC1): `docs/design.md` -> `redesignB`, the
 * Kotlin roles in [RedesignBColor], and the `redesignB-tokens` dataset of `docs/design.html` that
 * builds its Redesign B swatches. A missing, extra, duplicate, malformed or different entry fails
 * with its mode and key. The two docs are inputs of this test task (`core/ui/build.gradle.kts`), so
 * a docs-only edit reruns it.
 */
class RedesignBDesignSyncTest {

    /** One source's view of the Redesign B tokens, plus every problem found while reading it. */
    private class Snapshot(val source: String) {
        /** `colors.light.background` -> `#F2F5FC`; folders `folders.light.dom` -> `#A,#B`; scrim `scrimAlpha.light` -> `0.48`. */
        val values = linkedMapOf<String, String>()
        val problems = mutableListOf<String>()

        fun put(path: String, value: String) {
            if (values.put(path, value) != null) problems += "$source: duplicate entry $path"
        }
    }

    @Test
    fun designMdKotlinAndTheHtmlDatasetHoldTheSameRedesignBValues() {
        val root = findProjectRoot()
        val sources = listOf(
            readDesignMd(File(root, "docs/design.md")),
            kotlinSnapshot(),
            readHtmlDataset(File(root, "docs/design.html"))
        )
        val problems = sources.flatMap { it.problems }.toMutableList()
        val paths = sources.flatMap { it.values.keys }.toSortedSet()
        paths.forEach { path ->
            val present = sources.filter { path in it.values }
            val absent = sources.filter { path !in it.values }
            if (absent.isNotEmpty()) {
                problems += "${describe(path)}: missing in ${absent.joinToString { it.source }} (present in ${present.joinToString { it.source }})"
            } else if (!sources.all { sameValue(path, it.values.getValue(path), present.first().values.getValue(path)) }) {
                problems += "${describe(path)}: ${sources.joinToString("; ") { "${it.source}=${it.values.getValue(path)}" }}"
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun theHtmlRedesignBSectionHasNoHexLiteralOutsideItsDataset() {
        val html = File(findProjectRoot(), "docs/design.html").readText()
        val begin = html.indexOf(SECTION_BEGIN)
        val end = html.indexOf(SECTION_END)
        assertTrue("design.html needs $SECTION_BEGIN and $SECTION_END around the Redesign B section", begin in 0 until end)
        val section = html.substring(begin, end)
        val withoutDataset = section.replace(DATASET_SCRIPT, "")
        assertTrue("the Redesign B section must contain its dataset script", withoutDataset.length < section.length)
        val literals = HEX_LITERAL.findAll(withoutDataset).map { it.value }.toList()
        assertTrue("hex literals outside the redesignB-tokens dataset: $literals", literals.isEmpty())
    }

    private fun kotlinSnapshot(): Snapshot {
        val snapshot = Snapshot("kotlin")
        mapOf("light" to RedesignBColor.light, "dark" to RedesignBColor.dark).forEach { (mode, tokens) ->
            tokens.forEach { (key, color) -> snapshot.put("colors.$mode.$key", hex(color)) }
        }
        mapOf("light" to RedesignBColor.folderLight, "dark" to RedesignBColor.folderDark).forEach { (mode, folders) ->
            folders.forEach { (name, pair) -> snapshot.put("folders.$mode.$name", "${hex(pair.first)},${hex(pair.second)}") }
        }
        snapshot.put("scrimAlpha.light", RedesignBColor.ModalScrimAlphaLight.toString())
        snapshot.put("scrimAlpha.dark", RedesignBColor.ModalScrimAlphaDark.toString())
        return snapshot
    }

    /**
     * Reads `redesignB:` of design.md: `colors.light|dark` entries (`key: "#RRGGBB"`, optionally
     * followed by a `# comment`), `folders.light|dark` entries (`name: ["#RRGGBB", "#RRGGBB"]`) and
     * the two `stateAlpha` scrim numbers. Anything else inside those groups is reported as malformed.
     */
    private fun readDesignMd(file: File): Snapshot {
        val snapshot = Snapshot("design.md")
        val lines = file.readLines()
        val start = lines.indexOfFirst { it.trimEnd() == "redesignB:" }
        if (start < 0) {
            snapshot.problems += "design.md: no top-level redesignB group"
            return snapshot
        }
        val stack = mutableListOf<Pair<Int, String>>()
        for (index in start + 1 until lines.size) {
            val line = lines[index]
            if (line.isBlank() || line.trimStart().startsWith("#")) continue
            val indent = line.length - line.trimStart().length
            if (indent == 0) break
            while (stack.isNotEmpty() && stack.last().first >= indent) stack.removeAt(stack.size - 1)
            val match = ENTRY.matchEntire(line.trim())
            val inTokens = stack.firstOrNull()?.second in TOKEN_GROUPS
            if (match == null) {
                if (inTokens) snapshot.problems += "design.md line ${index + 1}: malformed line '${line.trim()}'"
                continue
            }
            val (key, rest) = match.destructured
            val path = (stack.map { it.second } + key).joinToString(".")
            if (rest.isEmpty() || rest.startsWith("#")) {
                if (inTokens && stack.size == 2) snapshot.problems += "design.md line ${index + 1} ($path): nested group is not a token"
                stack += indent to key
                continue
            }
            val where = "design.md line ${index + 1} ($path)"
            when {
                path.startsWithAny("colors.light.", "colors.dark.") && stack.size == 2 -> {
                    val hex = HEX_VALUE.matchEntire(rest)?.groupValues?.get(1)
                    if (hex == null) snapshot.problems += "$where: malformed colour '$rest'" else snapshot.put(path, hex)
                }
                path.startsWithAny("folders.light.", "folders.dark.") && stack.size == 2 -> {
                    val pair = FOLDER_VALUE.matchEntire(rest)
                    if (pair == null) snapshot.problems += "$where: malformed folder pair '$rest'"
                    else snapshot.put(path, "${pair.groupValues[1]},${pair.groupValues[2]}")
                }
                path == "stateAlpha.modal-scrim-light" || path == "stateAlpha.modal-scrim-dark" -> {
                    val alpha = ALPHA_VALUE.matchEntire(rest)?.groupValues?.get(1)
                    if (alpha == null) snapshot.problems += "$where: malformed alpha '$rest'"
                    else snapshot.put("scrimAlpha.${path.substringAfterLast('-')}", alpha)
                }
                path.startsWith("colors.") || path.startsWith("folders.") ->
                    snapshot.problems += "$where: unexpected entry '$rest'"
            }
        }
        return snapshot
    }

    /**
     * Reads the JSON dataset of design.html one entry per line (`"key": "#RRGGBB"`, folder pairs as
     * `"name": ["#RRGGBB", "#RRGGBB"]`, scrim alphas as numbers), tracking the nesting by its braces.
     */
    private fun readHtmlDataset(file: File): Snapshot {
        val snapshot = Snapshot("design.html")
        val script = DATASET_SCRIPT.find(file.readText())
        if (script == null) {
            snapshot.problems += "design.html: no <script type=\"application/json\" id=\"redesignB-tokens\"> dataset"
            return snapshot
        }
        val stack = mutableListOf<String>()
        script.groupValues[1].lines().forEachIndexed { offset, raw ->
            val line = raw.trim().removeSuffix(",")
            val where = "design.html dataset line ${offset + 1}"
            when {
                line.isEmpty() -> Unit
                line == "{" -> if (stack.isNotEmpty()) snapshot.problems += "$where: unexpected '{'"
                line == "}" -> if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
                JSON_OBJECT_OPEN.matches(line) -> stack += JSON_OBJECT_OPEN.matchEntire(line)!!.groupValues[1]
                else -> {
                    val entry = JSON_ENTRY.matchEntire(line)
                    if (entry == null) {
                        snapshot.problems += "$where: malformed entry '$line'"
                        return@forEachIndexed
                    }
                    val key = entry.groupValues[1]
                    val value = entry.groupValues[2]
                    val path = (stack + key).joinToString(".")
                    val group = stack.firstOrNull()
                    val parsed = when {
                        group == "colors" && stack.size == 2 -> HEX_VALUE.matchEntire(value)?.groupValues?.get(1)
                        group == "folders" && stack.size == 2 ->
                            FOLDER_VALUE_JSON.matchEntire(value)?.let { "${it.groupValues[1]},${it.groupValues[2]}" }
                        else -> ALPHA_VALUE.matchEntire(value)?.groupValues?.get(1)?.takeIf { path.startsWith("scrimAlpha.") }
                    }
                    if (parsed == null) snapshot.problems += "$where ($path): malformed or misplaced value '$value'"
                    else snapshot.put(path, parsed)
                }
            }
        }
        return snapshot
    }

    private fun sameValue(path: String, first: String, second: String): Boolean =
        if (path.startsWith("scrimAlpha.")) abs(first.toDouble() - second.toDouble()) < 1e-6
        else first.equals(second, ignoreCase = true)

    private fun describe(path: String): String {
        val parts = path.split('.')
        return if (parts[0] == "scrimAlpha") "mode ${parts[1]} key scrim-alpha" else "mode ${parts[1]} key ${parts.drop(2).joinToString(".")}"
    }

    private fun hex(color: Color): String = String.format(Locale.ROOT, "#%06X", color.toArgb() and 0xFFFFFF)

    private fun String.startsWithAny(vararg prefixes: String): Boolean = prefixes.any { startsWith(it) }

    private fun findProjectRoot(): File {
        var current: File? = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists()) return current
            current = current.parentFile
        }
        error("Unable to locate BeamDocs project root")
    }

    private companion object {
        val TOKEN_GROUPS = setOf("colors", "folders")
        const val SECTION_BEGIN = "<!-- redesignB:begin -->"
        const val SECTION_END = "<!-- redesignB:end -->"
        val DATASET_SCRIPT = Regex("""<script type="application/json" id="redesignB-tokens">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
        val HEX_LITERAL = Regex("""#[0-9A-Fa-f]{3,8}\b""")
        val ENTRY = Regex("""([A-Za-z0-9-]+):\s*(.*)""")
        val HEX_VALUE = Regex(""""(#[0-9A-Fa-f]{6})"(?:\s+#.*)?""")
        val FOLDER_VALUE = Regex("""\[\s*"(#[0-9A-Fa-f]{6})"\s*,\s*"(#[0-9A-Fa-f]{6})"\s*\](?:\s+#.*)?""")
        val FOLDER_VALUE_JSON = Regex("""\[\s*"(#[0-9A-Fa-f]{6})"\s*,\s*"(#[0-9A-Fa-f]{6})"\s*\]""")
        val ALPHA_VALUE = Regex("""(0(?:\.\d+)?|1(?:\.0+)?)(?:\s+#.*)?""")
        val JSON_OBJECT_OPEN = Regex(""""([A-Za-z0-9-]+)":\s*\{""")
        val JSON_ENTRY = Regex(""""([A-Za-z0-9-]+)":\s*(.+)""")
    }
}
