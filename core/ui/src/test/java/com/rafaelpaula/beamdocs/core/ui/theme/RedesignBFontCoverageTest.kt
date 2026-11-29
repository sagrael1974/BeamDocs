package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.ResourceFont
import java.io.File
import java.nio.ByteBuffer
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bundled Bricolage Grotesque file covers the app (AC2): every character of every
 * `values*` `*.xml` resource file (strings, plurals, arrays) of every module (en, de, es, fr, it, nl, pl, pt) has a glyph in the font's
 * `cmap`, and the `fvar` table has the `opsz` and `wght` axes with a range that holds every value the
 * [RedesignBType] styles ask for. The file is read directly (a minimal TrueType table parser, no
 * dependency), so a font swapped for a subset or a static instance fails here with the character or
 * the axis and value that is missing.
 */
@OptIn(ExperimentalTextApi::class)
class RedesignBFontCoverageTest {

    @Test
    fun everyCharacterOfEveryLanguageHasAGlyph() {
        val root = findProjectRoot()
        val covered = TrueTypeFont(fontFile(root).readBytes()).codePoints()
        val missing = stringCharacters(root).filterKeys { it !in covered }
        assertTrue(
            "characters without a glyph in bricolage_grotesque.ttf: " +
                missing.entries.joinToString { (cp, files) -> "U+%04X '%s' (e.g. %s)".format(cp, String(Character.toChars(cp)), files.first()) },
            missing.isEmpty()
        )
    }

    @Test
    fun theVariationAxesCoverEveryValueTheStylesUse() {
        val axes = TrueTypeFont(fontFile(findProjectRoot()).readBytes()).axes()
        val used = usedAxisValues()
        val problems = mutableListOf<String>()
        listOf("opsz", "wght").forEach { tag ->
            val range = axes[tag]
            val values = used.getValue(tag)
            when {
                range == null -> problems += "axis $tag is missing from fvar (have ${axes.keys})"
                else -> values.filterNot { it in range }.forEach { problems += "axis $tag has range $range but a style needs $it" }
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
        assertEquals("every Bricolage style should contribute an opsz and a wght", setOf("opsz", "wght"), used.keys)
    }

    private fun usedAxisValues(): Map<String, Set<Float>> {
        val styles = RedesignBType.typography.let {
            listOf(
                it.displayLarge, it.displayMedium, it.displaySmall, it.headlineLarge, it.headlineMedium,
                it.headlineSmall, it.titleLarge, RedesignBType.screenTitle
            )
        }
        val values = mutableMapOf<String, MutableSet<Float>>()
        styles.forEach { style ->
            val font = (style.fontFamily as FontListFontFamily).fonts.single() as ResourceFont
            font.variationSettings.settings.forEach { values.getOrPut(it.axisName) { mutableSetOf() } += it.toVariationValue(null) }
        }
        return values
    }

    /** Code point -> the first `values*` XML file it appears in, whitespace and control characters left out. */
    private fun stringCharacters(root: File): Map<Int, String> {
        val found = linkedMapOf<Int, String>()
        val files = root.walkTopDown()
            .onEnter { it.name !in IGNORED_DIRECTORIES }
            .filter { it.isFile && it.extension == "xml" && it.parentFile.name.startsWith("values") }
            .filter { "src/main/res" in it.invariantPath() }
            .sortedBy { it.path }
            .toList()
        assertTrue("no values XML found under $root", files.isNotEmpty())
        val builder = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        files.forEach { file ->
            val text = builder.parse(file).documentElement.textContent
            ESCAPE.replace(text) { match ->
                match.groupValues[1].ifEmpty { null }?.toInt(16)?.let { String(Character.toChars(it)) } ?: match.groupValues[2]
            }.codePoints().forEach { cp ->
                if (!Character.isWhitespace(cp) && !Character.isISOControl(cp)) {
                    found.putIfAbsent(cp, file.relativeTo(root).invariantPath())
                }
            }
        }
        return found
    }

    private fun File.invariantPath(): String = path.replace(File.separatorChar, '/')

    private fun fontFile(root: File): File =
        File(root, "core/ui/src/main/res/font/bricolage_grotesque.ttf").also { assertTrue("$it is missing", it.isFile) }

    private fun findProjectRoot(): File {
        var current: File? = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists()) return current
            current = current.parentFile
        }
        error("Unable to locate BeamDocs project root")
    }

    /** The two tables of a TrueType file this test needs: `cmap` (formats 4 and 12) and `fvar`. */
    private class TrueTypeFont(bytes: ByteArray) {
        private val buffer = ByteBuffer.wrap(bytes)
        private val tables: Map<String, Int>

        init {
            require(buffer.getInt(0) == 0x00010000 || buffer.getInt(0) == 0x74727565) { "not a TrueType font" }
            val count = u16(4)
            tables = (0 until count).associate { index ->
                val record = 12 + index * 16
                String(bytes, record, 4, Charsets.US_ASCII) to buffer.getInt(record + 8)
            }
        }

        private fun u16(offset: Int) = buffer.getShort(offset).toInt() and 0xFFFF
        private fun u32(offset: Int) = buffer.getInt(offset).toLong() and 0xFFFFFFFFL
        private fun table(tag: String) = requireNotNull(tables[tag]) { "font has no $tag table" }

        fun codePoints(): Set<Int> {
            val cmap = table("cmap")
            val result = mutableSetOf<Int>()
            repeat(u16(cmap + 2)) { index ->
                val subtable = cmap + u32(cmap + 4 + index * 8 + 4).toInt()
                when (u16(subtable)) {
                    4 -> format4(subtable, result)
                    12 -> format12(subtable, result)
                }
            }
            return result
        }

        private fun format4(start: Int, into: MutableSet<Int>) {
            val segments = u16(start + 6) / 2
            val ends = start + 14
            val starts = ends + segments * 2 + 2
            val deltas = starts + segments * 2
            val rangeOffsets = deltas + segments * 2
            for (segment in 0 until segments) {
                val first = u16(starts + segment * 2)
                val last = u16(ends + segment * 2)
                val delta = u16(deltas + segment * 2)
                val rangeOffset = u16(rangeOffsets + segment * 2)
                for (code in first..last) {
                    if (code == 0xFFFF) continue
                    val glyph = if (rangeOffset == 0) {
                        (code + delta) and 0xFFFF
                    } else {
                        val at = rangeOffsets + segment * 2 + rangeOffset + (code - first) * 2
                        u16(at).let { if (it == 0) 0 else (it + delta) and 0xFFFF }
                    }
                    if (glyph != 0) into += code
                }
            }
        }

        private fun format12(start: Int, into: MutableSet<Int>) {
            repeat(u32(start + 12).toInt()) { group ->
                val record = start + 16 + group * 12
                val first = u32(record).toInt()
                val last = u32(record + 4).toInt()
                val glyph = u32(record + 8).toInt()
                for (code in first..last) if (glyph + (code - first) != 0) into += code
            }
        }

        /** Axis tag -> its `[min, max]` range from `fvar`. */
        fun axes(): Map<String, ClosedFloatingPointRange<Float>> {
            val fvar = table("fvar")
            val axesOffset = fvar + u16(fvar + 4)
            val axisCount = u16(fvar + 8)
            val axisSize = u16(fvar + 10)
            return (0 until axisCount).associate { index ->
                val axis = axesOffset + index * axisSize
                val tag = ByteArray(4) { buffer.get(axis + it) }.toString(Charsets.US_ASCII)
                tag to (fixed(axis + 4)..fixed(axis + 12))
            }
        }

        private fun fixed(offset: Int): Float = buffer.getInt(offset) / 65536f
    }

    private companion object {
        val IGNORED_DIRECTORIES = setOf(".git", ".gradle", ".idea", ".kotlin", ".claude", "build", "build-logic", "tmp", "node_modules")

        /** `\uXXXX` or a backslash escape (`\'`, `\"`, `\n`, `\@`, `\?`) as Android resource strings write them. */
        val ESCAPE = Regex("""\\u([0-9a-fA-F]{4})|\\(.)""")
    }
}
