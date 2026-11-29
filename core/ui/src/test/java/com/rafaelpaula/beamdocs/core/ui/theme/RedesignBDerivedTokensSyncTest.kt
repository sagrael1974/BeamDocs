package com.rafaelpaula.beamdocs.core.ui.theme

import com.rafaelpaula.beamdocs.core.ui.theme.RedesignBDerivedTokens.Origin
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Holds [RedesignBDerivedTokens] equal to the marked lines of `docs/design.md` -> `redesignB` (F4b
 * AC4). A marked line is a value line (`key: value`) whose end is `# derived (F1|F2|F3)`; prose that
 * mentions the mark, comment lines and text outside the `redesignB` group do not count. The sets must
 * match in both directions, entry by entry with the origin, so a mark removed, added or changed from
 * F1 to F2 fails with its token path. `design.md` is an input of this test task
 * (`core/ui/build.gradle.kts`), so a docs-only edit reruns it.
 */
class RedesignBDerivedTokensSyncTest {

    @Test
    fun theDerivedListEqualsTheMarkedLinesOfDesignMd() {
        val document = markedEntries(File(findProjectRoot(), "docs/design.md").readLines())
        val code = RedesignBDerivedTokens.entries
        val problems = mutableListOf<String>()
        (document.keys + code.map { it.path }).toSortedSet().forEach { path ->
            val inDocument = document[path]
            val inCode = code.filter { it.path == path }.map { it.origin }
            when {
                inCode.size > 1 -> problems += "$path: listed ${inCode.size} times in RedesignBDerivedTokens"
                inDocument == null -> problems += "$path: not marked in design.md (listed in RedesignBDerivedTokens as ${inCode.single()})"
                inCode.isEmpty() -> problems += "$path: marked ${inDocument} in design.md, missing in RedesignBDerivedTokens"
                inDocument != inCode.single() -> problems += "$path: design.md says $inDocument, RedesignBDerivedTokens says ${inCode.single()}"
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
        assertEquals("F1/F2/F3 marks", listOf(46, 6, 2), Origin.values().map { origin -> code.count { it.origin == origin } })
    }

    @Test
    fun proseAndCommentsAndOtherGroupsDoNotCountAsMarks() {
        val lines = """
            other:
              x: 1  # derived (F1)
            redesignB:
              note: A line ending in "# derived (F1)" is prose, not a mark # derived (F2) in the middle too
              # surface: "#FFFFFF"  # derived (F1)
              colors:
                light:
                  surface-dim: "#DBE2F2"  # derived (F1)
                  surface: "#FFFFFF"
              typography:
                foundation:
                  body-large:
                    lineHeight: 24sp  # derived (F2)
              rounded:
                sm: 8dp  # derived (F3)
            tail:
              y: 2  # derived (F1)
        """.trimIndent().lines()
        assertEquals(
            mapOf(
                "colors.light.surface-dim" to Origin.F1,
                "typography.body-large.lineHeight" to Origin.F2,
                "rounded.sm" to Origin.F3
            ),
            markedEntries(lines)
        )
    }

    /** Every value line of the `redesignB` group that ends in a derived mark, by key path without `foundation`. */
    private fun markedEntries(lines: List<String>): Map<String, Origin> {
        val start = lines.indexOfFirst { it.trimEnd() == "redesignB:" }
        assertTrue("design.md has no top-level redesignB group", start >= 0)
        val stack = mutableListOf<Pair<Int, String>>()
        val marked = linkedMapOf<String, Origin>()
        for (index in start + 1 until lines.size) {
            val line = lines[index]
            if (line.isBlank() || line.trimStart().startsWith("#")) continue
            val indent = line.length - line.trimStart().length
            if (indent == 0) break
            val match = KEY_LINE.matchEntire(line) ?: continue
            while (stack.isNotEmpty() && stack.last().first >= indent) stack.removeAt(stack.size - 1)
            val key = match.groupValues[1]
            if (match.groupValues[2].isBlank()) {
                stack += indent to key
                continue
            }
            val mark = MARK.find(line) ?: continue
            val path = (stack.map { it.second }.filter { it != "foundation" } + key).joinToString(".")
            marked[path] = Origin.valueOf(mark.groupValues[1])
        }
        return marked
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
        val KEY_LINE = Regex("""\s*([A-Za-z0-9_-]+):(.*)""")
        val MARK = Regex("""\s#\s*derived \((F[123])\)\s*$""")
    }
}
