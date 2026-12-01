package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The bottom shell's large-font label cap (`docs/design.md` -> Large font, `navigation-labels`) has
 * one implementation, `cappedShellLabelStyle` in `ShellLabelScale.kt` (`:core:ui`), and one constant,
 * `BeamUi.shellNavLabelMaxScale`. The shell's tabs and the selection bar call the function; no other
 * production file reads the constant, so a second conversion cannot appear beside it (slice 2.3b).
 */
class ShellLabelCapOwnershipTest {

    @Test
    fun theCapConstantIsReadOnlyByTheOneConversion() {
        assertEquals(
            setOf(TOKENS, CAP),
            filesContaining("shellNavLabelMaxScale")
        )
    }

    @Test
    fun theTabsAndTheSelectionBarCallTheOneConversion() {
        assertEquals(
            setOf(CAP, TABS, BAR),
            filesContaining("cappedShellLabelStyle")
        )
    }

    private fun filesContaining(name: String): Set<String> =
        ProductionSourceCorpus.files(listOf("main", "release", "debug"))
            .filter { file -> codeLines(file).any { name in it } }
            .map { it.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath }
            .toSet()

    /** The file's lines without KDoc and line comments, which may name the cap to explain it. */
    private fun codeLines(file: java.io.File): List<String> = file.readLines().filterNot { line ->
        val trimmed = line.trim()
        trimmed.startsWith("*") || trimmed.startsWith("/*") || trimmed.startsWith("//")
    }

    private companion object {
        const val TOKENS = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/BeamUi.kt"
        const val CAP = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/layout/ShellLabelScale.kt"
        const val TABS = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/BottomNavTabs.kt"
        const val BAR =
            "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/BulkActionBar.kt"
    }
}
