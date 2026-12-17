package com.rafaelpaula.beamdocs.core.ui.theme

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screen registry of Redesign B step 2 (`docs/design.md` -> Screen opt-in (step 2)).
 *
 * - R1: [RedesignBScreens] is exactly the set of rows whose design is `RedesignB` in the "Screen
 *   registry" table of `design.md`, and that table has one row for every [BeamScreen] value, no
 *   unknown and no duplicate row. `design.md` is an input of this test task
 *   (`core/ui/build.gradle.kts`), so a docs-only edit reruns it.
 * - R2: [beamDesignFor] gives Redesign B exactly for the registered screens.
 * - R3: the `md` and `lg` radii, the [BeamRadius] reads observed on the rendered Start path when 2.1
 *   was planned (not held by a source check), are equal in both designs.
 */
class BeamScreenRegistryTest {

    @Test
    fun registryEqualsTheDesignTableInBothDirections() {
        val problems = mutableListOf<String>()
        val rows = readRegistryTable(File(findProjectRoot(), "docs/design.md"), problems)
        val names = BeamScreen.entries.map { it.name }.toSet()
        rows.groupingBy { it.first }.eachCount().filterValues { it > 1 }.keys
            .forEach { problems += "$it: more than one row" }
        rows.map { it.first }.filterNot { it in names }.forEach { problems += "$it: row for no BeamScreen value" }
        names.filterNot { name -> rows.any { it.first == name } }.forEach { problems += "$it: no row in the table" }
        rows.filterNot { it.second in DESIGN_NAMES }.forEach { problems += "${it.first}: unknown design ${it.second}" }
        val documented = rows.filter { it.second == BeamDesign.RedesignB.name }.map { it.first }.toSortedSet()
        val registered = RedesignBScreens.map { it.name }.toSortedSet()
        if (documented != registered) problems += "design.md RedesignB rows $documented; RedesignBScreens $registered"
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun designForGivesRedesignBExactlyForTheRegisteredScreens() {
        BeamScreen.entries.forEach { screen ->
            val expected = if (screen in RedesignBScreens) BeamDesign.RedesignB else BeamDesign.QuietProfessional
            assertEquals(screen.name, expected, beamDesignFor(screen))
        }
        assertTrue("Start is registered since 2.1", BeamScreen.Start in RedesignBScreens)
        assertEquals(BeamDesign.RedesignB, beamDesignFor(BeamScreen.Start))
        assertTrue("Dokumenty and its nested list route are registered since S3-B1", BeamScreen.Folders in RedesignBScreens)
        assertEquals(BeamDesign.RedesignB, beamDesignFor(BeamScreen.Folders))
        assertEquals(BeamDesign.RedesignB, beamDesignFor(BeamScreen.DocumentList))
        // Search is B since `szukaj-b-screen` (2026-12-17); its overlay keeps its one wrapper.
        assertEquals(BeamDesign.RedesignB, beamDesignFor(BeamScreen.Search))
        // Detail is B since `podglad-b-screen`; the editor it hosts renders Detail's design, so FillSign stays unregistered.
        assertEquals(BeamDesign.RedesignB, beamDesignFor(BeamScreen.Detail))
        assertEquals(BeamDesign.QuietProfessional, beamDesignFor(BeamScreen.FillSign))
    }

    @Test
    fun startRadiiAreEqualInBothDesigns() {
        assertEquals("md", BeamRadius.md, RedesignBRadius.md)
        assertEquals("lg", BeamRadius.lg, RedesignBRadius.lg)
    }

    /** (screen, design) per row of the table after the [TABLE_HEADING] line, up to the first non-table line. */
    private fun readRegistryTable(file: File, problems: MutableList<String>): List<Pair<String, String>> {
        val lines = file.readLines()
        val heading = lines.indexOfFirst { it.trim() == TABLE_HEADING }
        if (heading < 0) {
            problems += "design.md has no line '$TABLE_HEADING'"
            return emptyList()
        }
        val table = lines.drop(heading + 1).dropWhile { it.isBlank() }.takeWhile { it.trimStart().startsWith("|") }
        if (table.size < 3) problems += "the registry table has no rows"
        return table.drop(2).mapNotNull { line ->
            val cells = line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim().trim('`') }
            if (cells.size < 2) {
                problems += "malformed row: $line"
                null
            } else {
                cells[0] to cells[1]
            }
        }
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
        const val TABLE_HEADING = "#### Screen registry"
        val DESIGN_NAMES = BeamDesign.entries.map { it.name }.toSet()
    }
}
