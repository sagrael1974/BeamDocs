package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.ResourceFont
import com.rafaelpaula.beamdocs.core.ui.R
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the Redesign B type scale equal in two places (AC1): `docs/design.md` ->
 * `redesignB.typography` and the styles of [RedesignBType]. Per key it compares the family, size,
 * weight, line height and tracking; the Bricolage styles are also checked down to the font resource,
 * the `wght` axis and the fixed `opsz` axis (the nominal size in sp). A missing, extra, duplicate,
 * malformed or different entry fails with its key. `design.md` is an input of this test task
 * (`core/ui/build.gradle.kts`), so a docs-only edit reruns it.
 */
@OptIn(ExperimentalTextApi::class)
class RedesignBTypeSyncTest {

    private class Entry(val values: MutableMap<String, String> = linkedMapOf())

    @Test
    fun designMdAndKotlinHoldTheSameTypeScale() {
        val problems = mutableListOf<String>()
        val design = readDesignMd(File(findProjectRoot(), "docs/design.md"), problems)
        val kotlin = kotlinStyles()
        (design.keys + kotlin.keys).toSortedSet().forEach { key ->
            val doc = design[key]
            val code = kotlin[key]
            when {
                doc == null -> problems += "$key: missing in design.md (present in Kotlin)"
                code == null -> problems += "$key: missing in Kotlin (present in design.md)"
                else -> PROPERTIES.forEach { property ->
                    val expected = doc.values[property]
                    val actual = describe(code, property)
                    if (expected != actual) problems += "$key.$property: design.md=$expected; kotlin=$actual"
                }
            }
        }
        problems += bricolageProblems(kotlin)
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun everyMaterialTypographySlotHasADesignEntry() {
        val slots = Typography::class.java.methods
            .filter { it.returnType == TextStyle::class.java && it.parameterCount == 0 && it.name.startsWith("get") }
            .map { it.name.removePrefix("get") }
            .filterNot { "Emphasized" in it }
            .map { kebab(it) }
            .toSet()
        val expected = kotlinStyles().keys - NON_MATERIAL_STYLES
        assertTrue("Typography slots without a Redesign B style / styles without a slot: ${(slots - expected) + (expected - slots)}", slots == expected)
    }

    /** Every `redesignB.typography` key of the design document, in Kotlin's naming. */
    private fun kotlinStyles(): Map<String, TextStyle> {
        val t = RedesignBType.typography
        return linkedMapOf(
            "screen-title" to RedesignBType.screenTitle,
            "primary-action-label" to RedesignBType.primaryActionLabel, "field-label" to RedesignBType.fieldLabel,
            "search-field-text" to RedesignBType.searchFieldText,
            "display-large" to t.displayLarge, "display-medium" to t.displayMedium, "display-small" to t.displaySmall,
            "headline-large" to t.headlineLarge, "headline-medium" to t.headlineMedium, "headline-small" to t.headlineSmall,
            "title-large" to t.titleLarge, "title-medium" to t.titleMedium, "title-small" to t.titleSmall,
            "body-large" to t.bodyLarge, "body-medium" to t.bodyMedium, "body-small" to t.bodySmall,
            "label-large" to t.labelLarge, "label-medium" to t.labelMedium, "label-small" to t.labelSmall
        )
    }

    private fun describe(style: TextStyle, property: String): String? = when (property) {
        "fontFamily" -> when {
            style.fontFamily === AppFontFamily -> ROBOTO
            bricolageFont(style) != null -> BRICOLAGE
            else -> "unknown font family ${style.fontFamily}"
        }
        "fontSize" -> "${trimmed(style.fontSize.value)}sp"
        "fontWeight" -> style.fontWeight?.weight?.toString()
        "lineHeight" -> "${trimmed(style.lineHeight.value)}sp"
        "letterSpacing" -> "${trimmed(style.letterSpacing.value)}sp"
        else -> null
    }

    /** `15.0` -> `15`, `22.5` stays: a fractional value must not match a whole one in design.md. */
    private fun trimmed(value: Float): String = value.toString().removeSuffix(".0")

    private fun bricolageFont(style: TextStyle): ResourceFont? =
        (style.fontFamily as? FontListFontFamily)?.fonts?.singleOrNull() as? ResourceFont

    /** A Bricolage style loads the bundled file with its own `wght` and an `opsz` equal to its size. */
    private fun bricolageProblems(styles: Map<String, TextStyle>): List<String> = styles.mapNotNull { (key, style) ->
        val font = bricolageFont(style) ?: return@mapNotNull null
        val axes = font.variationSettings.settings.associate { it.axisName to it.toVariationValue(null) }
        when {
            font.resId != R.font.bricolage_grotesque -> "$key: Bricolage style does not load R.font.bricolage_grotesque"
            font.weight != style.fontWeight -> "$key: font weight ${font.weight} differs from the style weight ${style.fontWeight}"
            axes["wght"] != style.fontWeight?.weight?.toFloat() -> "$key: wght axis ${axes["wght"]} differs from the style weight ${style.fontWeight}"
            axes["opsz"] != style.fontSize.value -> "$key: opsz axis ${axes["opsz"]} differs from the nominal size ${style.fontSize.value}"
            axes.keys != setOf("wght", "opsz") -> "$key: unexpected variation axes ${axes.keys}"
            else -> null
        }
    }

    /**
     * Reads `redesignB.typography` of design.md: style entries (`key:` at four spaces) with the five
     * properties at six spaces, a trailing `# comment` allowed. The `fonts` and `foundation` groups
     * hold prose and are skipped.
     */
    private fun readDesignMd(file: File, problems: MutableList<String>): Map<String, Entry> {
        val lines = file.readLines()
        val start = lines.indexOfFirst { it.trimEnd() == "redesignB:" }
        if (start < 0) return emptyMap<String, Entry>().also { problems += "design.md: no top-level redesignB group" }
        val typography = (start + 1 until lines.size).firstOrNull { lines[it].trimEnd() == "  typography:" }
        if (typography == null) return emptyMap<String, Entry>().also { problems += "design.md: no redesignB.typography group" }
        val entries = linkedMapOf<String, Entry>()
        var current: String? = null
        for (index in typography + 1 until lines.size) {
            val line = lines[index]
            if (line.isBlank() || line.trimStart().startsWith("#")) continue
            val indent = line.length - line.trimStart().length
            if (indent <= 2) break
            val match = ENTRY.matchEntire(line.trim())
            val where = "design.md line ${index + 1}"
            if (match == null) {
                problems += "$where: malformed line '${line.trim()}'"
                continue
            }
            val (key, rest) = match.destructured
            if (indent == 4) {
                current = key.takeUnless { it in PROSE_GROUPS }
                if (current != null) {
                    if (key in entries) problems += "$where: duplicate style $key"
                    entries.getOrPut(key) { Entry() }
                    if (rest.isNotEmpty() && !rest.startsWith("#")) problems += "$where: style $key must be a group"
                }
            } else if (indent == 6 && current != null) {
                val value = rest.substringBefore(" #").trim()
                when {
                    key !in PROPERTIES -> problems += "$where ($current): unknown property $key"
                    value.isEmpty() -> problems += "$where ($current.$key): empty value"
                    entries.getValue(current).values.put(key, value) != null -> problems += "$where ($current.$key): duplicate property"
                }
            }
        }
        return entries
    }

    private fun kebab(camel: String): String = camel.replace(Regex("([a-z])([A-Z])"), "$1-$2").lowercase()

    private fun findProjectRoot(): File {
        var current: File? = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists()) return current
            current = current.parentFile
        }
        error("Unable to locate BeamDocs project root")
    }

    private companion object {
        const val ROBOTO = "Roboto Flex"
        const val BRICOLAGE = "Bricolage Grotesque"
        val PROPERTIES = listOf("fontFamily", "fontSize", "fontWeight", "lineHeight", "letterSpacing")
        val PROSE_GROUPS = setOf("fonts", "foundation")

        /** The B styles that are not a Material 3 typography slot. */
        val NON_MATERIAL_STYLES = setOf("screen-title", "primary-action-label", "field-label", "search-field-text")
        val ENTRY = Regex("""([A-Za-z0-9-]+):\s*(.*)""")
    }
}
