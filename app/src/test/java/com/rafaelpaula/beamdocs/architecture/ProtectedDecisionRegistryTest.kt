package com.rafaelpaula.beamdocs.architecture

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps `docs/codex/PROTECTED_DECISION_REGISTRY.md` complete and pointing at real code (K1).
 *
 * The protected areas are read from `AGENTS.md` -> Protected Areas, so an area added there without
 * a registry row fails here, and so does a row whose area is no longer listed. Every backticked
 * repository path in the table must exist, and a `path#function` reference must name a function
 * declared in that file. Gate and behaviour-test references must point into test sources, owners
 * into production sources. A required cell is either filled or says `none: <reason>`.
 *
 * What this does not check: whether a gate really detects what its cell says. That is read when
 * the row is written and reviewed; the registry's own rules say so.
 */
class ProtectedDecisionRegistryTest {

    @Test
    fun theRegistryMatchesTheProtectedAreasAndTheRepository() {
        val root = ProductionSourceCorpus.rootDir
        // A Windows checkout may carry CRLF; the parsers split on blank lines.
        val areas = protectedAreas(root.resolve(AGENTS_FILE).readText().replace("\r\n", "\n"))
        val rows = registryRows(root.resolve(REGISTRY_FILE).readText().replace("\r\n", "\n"))
        assertTrue("AGENTS.md lists too few protected areas to have been parsed: $areas", areas.size > 1)
        assertTrue("the registry has no rows", rows.isNotEmpty())

        assertEquals(emptyList<String>(), problems(areas, rows) { path -> root.resolve(path).takeIf(File::isFile)?.readText() })
    }

    @Test
    fun eachKindOfBrokenRowIsReported() {
        val files = mapOf(
            "app/src/main/Owner.kt" to "class Owner",
            "app/src/test/GateTest.kt" to "class GateTest { @Test fun detects() = Unit\n @Test fun `with spaces`() = Unit }",
            GRADLE_GATE to "object Rules { fun check() = Unit }",
            UNLISTED_BUILD_LOGIC to "class Plugin { fun apply() = Unit }",
        )
        val read: (String) -> String? = files::get
        val good = listOf(
            "alpha", "decision", "`app/src/main/Owner.kt`",
            "detects x: `app/src/test/GateTest.kt#detects`, `app/src/test/GateTest.kt#with spaces`",
            "`app/src/test/GateTest.kt`", "JVM, CI",
        )
        val none = listOf("beta", "decision", "none: no code", "none: no gate", "none: no test", "manual")
        assertEquals(emptyList<String>(), problems(listOf("alpha", "beta"), listOf(good, none), read))
        val gradleGate = good.replaceAt(3, "detects x: `$GRADLE_GATE#check`")
        assertEquals(emptyList<String>(), problems(listOf("alpha"), listOf(gradleGate), read))

        fun reported(areas: List<String>, row: List<String>, expected: String) {
            val found = problems(areas, listOf(row), read)
            assertTrue("expected '$expected' in $found", found.any { expected in it })
        }
        reported(listOf("alpha", "beta"), good, "beta has no row")
        reported(listOf("beta"), good, "not a protected area")
        reported(listOf("alpha"), good.replaceAt(2, "`app/src/main/Missing.kt`"), "does not exist")
        reported(listOf("alpha"), good.replaceAt(3, "x: `app/src/test/GateTest.kt#missing`"), "declares no function missing")
        reported(listOf("alpha"), good.replaceAt(4, "`app/src/test/MissingTest.kt`"), "does not exist")
        reported(listOf("alpha"), good.replaceAt(4, ""), "is empty")
        reported(listOf("alpha"), good.replaceAt(5, " "), "is empty")
        reported(listOf("alpha"), good.replaceAt(3, "none"), "needs a reason")
        reported(listOf("alpha"), good.replaceAt(3, "detects something"), "names no repository path")
        reported(listOf("alpha"), good.replaceAt(3, "x: `app/src/test/GateTest.kt`"), "names no test function")
        reported(listOf("alpha"), good.replaceAt(4, "`app/src/main/Owner.kt`"), "not a test source")
        reported(listOf("alpha"), good.replaceAt(2, "`app/src/test/GateTest.kt`"), "is a test source")
        reported(listOf("alpha"), good.replaceAt(3, "x: `$UNLISTED_BUILD_LOGIC#apply`"), "not a test source")
        reported(listOf("alpha"), good.replaceAt(4, "`$GRADLE_GATE`"), "not a test source")
        reported(listOf("alpha"), good.dropLast(1), "has 5 cells")
    }

    @Test
    fun theProtectedAreaListIsReadFromTheAgentsParagraph() {
        val agents = """
            ## Protected Areas

            Do not change these without explicit scope and the relevant source
            of truth update: first area; second, with a comma; third
            area.

            Each protected area has exactly one implementation site.
        """.trimIndent()
        assertEquals(listOf("first area", "second, with a comma", "third area"), protectedAreas(agents))
    }

    private fun List<String>.replaceAt(index: Int, value: String) = toMutableList().also { it[index] = value }

    private companion object {
        const val AGENTS_FILE = "AGENTS.md"
        const val REGISTRY_FILE = "docs/codex/PROTECTED_DECISION_REGISTRY.md"
        val COLUMNS = listOf("Area", "Decision", "Owning implementation", "Gate detects", "Behaviour test", "Runs")
        const val OWNER = 2
        const val GATE = 3
        const val TEST = 4
        val BACKTICKED = Regex("`([^`]+)`")
        val PATH_REFERENCE = Regex("""^[\w.-]+(/[\w.-]+)+\.\w+(#.+)?$""")
        val NONE_WITH_REASON = Regex("""^none: \S.*""")
        val TEST_SOURCE_SETS = listOf("/src/test/", "/src/androidTest/", "/src/sharedTest/")

        /**
         * Production files that implement a Gradle verification task and count as a gate, one by one.
         * A directory prefix would let any build-logic file pass as a gate.
         */
        val GRADLE_GATE_FILES = setOf(
            // :app:verifyReleasePrivacy (plugin beamdocs.release.privacy), run by the CI release step.
            "build-logic/src/main/kotlin/com/rafaelpaula/beamdocs/buildlogic/ReleasePrivacyRules.kt",
        )
        val GRADLE_GATE = GRADLE_GATE_FILES.single()

        /** A real build-logic file next to the gate that implements no verification task. */
        const val UNLISTED_BUILD_LOGIC = "build-logic/src/main/kotlin/com/rafaelpaula/beamdocs/buildlogic/AndroidLintConventionPlugin.kt"

        /** The semicolon-separated list in the paragraph that opens `AGENTS.md` -> Protected Areas. */
        fun protectedAreas(agents: String): List<String> {
            val section = agents.substringAfter("## Protected Areas", missingDelimiterValue = "")
            val paragraph = section.trim().substringBefore("\n\n").replace(Regex("""\s+"""), " ")
            check(paragraph.startsWith("Do not change these")) { "AGENTS.md -> Protected Areas: list paragraph not found" }
            return paragraph.substringAfter(":").trim().removeSuffix(".").split(";").map(String::trim)
        }

        /** The data rows of the table under `## Registry`, each as its trimmed cells. */
        fun registryRows(registry: String): List<List<String>> {
            val lines = registry.substringAfter("## Registry", missingDelimiterValue = "")
                .substringBefore("\n## ")
                .lines()
                .filter { it.trimStart().startsWith("|") }
            check(lines.size >= 2) { "$REGISTRY_FILE: no table under ## Registry" }
            check(cells(lines[0]) == COLUMNS) { "$REGISTRY_FILE: the header must be $COLUMNS, was ${cells(lines[0])}" }
            return lines.drop(2).map(::cells)
        }

        fun cells(line: String): List<String> = line.trim().removePrefix("|").removeSuffix("|").split("|").map(String::trim)

        fun problems(areas: List<String>, rows: List<List<String>>, read: (String) -> String?): List<String> {
            val shapeProblems = rows.filter { it.size != COLUMNS.size }
                .map { "a row has ${it.size} cells instead of ${COLUMNS.size}: ${it.firstOrNull()}" }
            val fullRows = rows.filter { it.size == COLUMNS.size }
            val covered = fullRows.map { it[0] }.toSet()
            return shapeProblems +
                areas.filterNot { it in covered }.map { "$it has no row" } +
                fullRows.filterNot { it[0] in areas }.map { "${it[0]} is not a protected area in $AGENTS_FILE" } +
                fullRows.flatMap { row -> rowProblems(row, read) }
        }

        fun rowProblems(row: List<String>, read: (String) -> String?): List<String> {
            val label = "${row[0]} / ${row[1]}"
            return COLUMNS.indices.flatMap { column ->
                val cell = row[column]
                val name = COLUMNS[column]
                val references = BACKTICKED.findAll(cell).map { it.groupValues[1] }.filter(PATH_REFERENCE::matches).toList()
                when {
                    cell.isBlank() -> listOf("$label: $name is empty")
                    column !in listOf(OWNER, GATE, TEST) -> emptyList()
                    cell.startsWith("none") ->
                        if (NONE_WITH_REASON.matches(cell)) emptyList() else listOf("$label: $name 'none' needs a reason")
                    references.isEmpty() -> listOf("$label: $name names no repository path and is not 'none: <reason>'")
                    column == GATE && references.none { '#' in it } -> listOf("$label: $name names no test function")
                    else -> references.flatMap { referenceProblems(label, name, column, it, read) }
                }
            }
        }

        fun referenceProblems(label: String, name: String, column: Int, reference: String, read: (String) -> String?): List<String> {
            val path = reference.substringBefore('#')
            val function = reference.substringAfter('#', missingDelimiterValue = "")
            val text = read(path) ?: return listOf("$label: $name path $path does not exist")
            val isTestSource = TEST_SOURCE_SETS.any { it in "/$path" } || (column == GATE && path in GRADLE_GATE_FILES)
            return listOfNotNull(
                "$label: $name $path is not a test source".takeIf { column != OWNER && !isTestSource },
                "$label: $name $path is a test source".takeIf { column == OWNER && isTestSource },
                "$label: $name $path declares no function $function".takeIf {
                    function.isNotEmpty() && !Regex("""fun\s+(`${Regex.escape(function)}`|${Regex.escape(function)})\s*\(""").containsMatchIn(text)
                },
            )
        }
    }
}
