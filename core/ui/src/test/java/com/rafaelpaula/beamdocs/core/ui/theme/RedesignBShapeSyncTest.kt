package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the Redesign B radii equal in two places (AC1): `docs/design.md` -> `redesignB.rounded`
 * (including `withoutTokenToday`) and [RedesignBRadius]. The key sets must match in both directions;
 * a missing, extra, malformed or different entry fails with its full YAML path. The Material slots
 * of [RedesignBShapes] must be built from the `sm`, `md`, `lg` and `xl` radii. `design.md` is an
 * input of this test task (`core/ui/build.gradle.kts`), so a docs-only edit reruns it.
 */
class RedesignBShapeSyncTest {

    @Test
    fun designMdAndKotlinHoldTheSameRadii() {
        val problems = mutableListOf<String>()
        val design = readRounded(File(findProjectRoot(), "docs/design.md"), problems)
        val kotlin = kotlinRadii()
        (design.keys + kotlin.keys).toSortedSet().forEach { path ->
            val doc = design[path]
            val code = kotlin[path]
            when {
                doc == null -> problems += "$path: missing in design.md (present in Kotlin)"
                code == null -> problems += "$path: missing in Kotlin (present in design.md)"
                doc != code -> problems += "$path: design.md=$doc; kotlin=$code"
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun materialSlotsUseTheSmMdLgAndXlRadii() {
        assertEquals(RoundedCornerShape(RedesignBRadius.sm), RedesignBShapes.small)
        assertEquals(RoundedCornerShape(RedesignBRadius.md), RedesignBShapes.medium)
        assertEquals(RoundedCornerShape(RedesignBRadius.lg), RedesignBShapes.large)
        assertEquals(RoundedCornerShape(RedesignBRadius.xl), RedesignBShapes.extraLarge)
        assertEquals(Shapes().extraSmall, RedesignBShapes.extraSmall)
    }

    /** Every `redesignB.rounded` path of the design document, in Kotlin's naming (kebab to camel). */
    private fun kotlinRadii(): Map<String, String> {
        val r = RedesignBRadius
        return linkedMapOf(
            "compact-action" to r.compactAction, "sm" to r.sm, "md" to r.md, "lg" to r.lg,
            "sheet" to r.sheet, "xl" to r.xl, "pill" to r.pill,
            "bottom-shell" to r.bottomShell, "bottom-shell-inner" to r.bottomShellInner,
            "withoutTokenToday.document-row" to r.documentRow,
            "withoutTokenToday.input-field" to r.inputField,
            "withoutTokenToday.search-field" to r.searchField,
            "withoutTokenToday.bento-tile" to r.bentoTile,
            "withoutTokenToday.preview-container" to r.previewContainer
        ).mapKeys { "rounded.${it.key}" }.mapValues { describe(it.value) }
    }

    private fun describe(dp: Dp): String = "${dp.value.toString().removeSuffix(".0")}dp"

    /**
     * Reads `redesignB.rounded`: radii (`key: 12dp`, a trailing `# comment` allowed) at four spaces
     * and the `withoutTokenToday` group's radii at six.
     */
    private fun readRounded(file: File, problems: MutableList<String>): Map<String, String> {
        val lines = file.readLines()
        val start = lines.indexOfFirst { it.trimEnd() == "redesignB:" }
        if (start < 0) return emptyMap<String, String>().also { problems += "design.md: no top-level redesignB group" }
        val rounded = (start + 1 until lines.size).firstOrNull { lines[it].trimEnd() == "  rounded:" }
        if (rounded == null) return emptyMap<String, String>().also { problems += "design.md: no redesignB.rounded group" }
        val entries = linkedMapOf<String, String>()
        var group: String? = null
        for (index in rounded + 1 until lines.size) {
            val line = lines[index]
            if (line.isBlank() || line.trimStart().startsWith("#")) continue
            val indent = line.length - line.trimStart().length
            if (indent <= 2) break
            val where = "design.md line ${index + 1}"
            val match = ENTRY.matchEntire(line.trim())
            if (match == null) {
                problems += "$where: malformed line '${line.trim()}'"
                continue
            }
            val (key, rest) = match.destructured
            val value = rest.substringBefore(" #").trim()
            when {
                indent == 4 && key == GROUP && value.isEmpty() -> group = key
                indent == 4 || (indent == 6 && group != null) -> {
                    if (indent == 4) group = null
                    val path = "rounded." + (if (indent == 6) "$group." else "") + key
                    if (!RADIUS.matches(value)) problems += "$where ($path): '$value' is not a radius like 12dp"
                    else if (entries.put(path, value) != null) problems += "$where ($path): duplicate key"
                }
                else -> problems += "$where: unexpected indentation"
            }
        }
        return entries
    }

    private fun findProjectRoot(): File {
        var current: File? = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists()) return current
            current = current.parentFile
        }
        error("Unable to locate BeamDocs project root")
    }

    private companion object {
        const val GROUP = "withoutTokenToday"
        val ENTRY = Regex("""([A-Za-z0-9-]+):\s*(.*)""")
        val RADIUS = Regex("""\d+dp""")
    }
}
