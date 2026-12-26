package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * wypelnij-b A, criterion 5: every role pair the Fill and Sign editor draws in Redesign B, light and
 * dark. Text 4.5:1, functional icons and the selection frame 3:1 (`BeamDocs_UI_System.md`). What lies
 * on the page takes the light roles in both themes ([BeamSigningOnPaper]) and is checked against both
 * papers. Disabled content has no floor.
 */
class FillSignContrastTest {

    private val modes = listOf("light" to RedesignBPaletteLight, "dark" to RedesignBPaletteDark)

    @Test
    fun textOnTheEditorsSurfacesReaches45() {
        modes.forEach { (mode, p) ->
            val dark = mode == "dark"
            val screen = if (dark) p.surface else p.surfaceLow
            val tools = if (dark) p.bottomNavContent else p.selectionBarContent
            val counter = if (dark) p.text to p.bottomNavContainer else p.inverseOnSurface to p.inverseSurface
            listOf(
                "title on the screen" to (p.text to screen),
                "Save on primary" to (p.onPrimary to p.primary),
                "tool label on the capsule" to (tools to p.bottomNavContainer),
                "armed tool label on the capsule" to (p.bottomNavSelectedContent to p.bottomNavContainer),
                "hint on its pill" to (p.text to p.surface),
                "hint Cancel on its pill" to (p.primaryLabel to p.surface),
                "Fit page and the counter" to counter
            ).forEach { (name, pair) -> assertAtLeast("$mode $name", pair.first, pair.second, 4.5) }
        }
    }

    @Test
    fun iconsOnTheEditorsSurfacesReach3() {
        modes.forEach { (mode, p) ->
            assertAtLeast("$mode Close on its button", p.iconPrimary, p.surface, 3.0)
            assertAtLeast("$mode armed tool icon on its pill", p.bottomNavSelectedContent, p.bottomNavSelectedContainer, 3.0)
        }
        assertAtLeast("element toolbar icons", BeamSigningOnPaper.onToolbar, BeamSigningOnPaper.toolbar, 3.0)
        assertAtLeast("element toolbar Done", BeamSigningOnPaper.toolbarDone, BeamSigningOnPaper.toolbar, 3.0)
    }

    @Test
    fun theSelectionFrameAndTheToolbarStandOutOnBothPapers() {
        listOf("light" to RedesignBColor.light, "dark" to RedesignBColor.dark).forEach { (mode, roles) ->
            val paper = roles.getValue("document-paper")
            assertAtLeast("$mode paper: frame", BeamSigningOnPaper.frame, paper, 3.0)
            assertAtLeast("$mode paper: toolbar", BeamSigningOnPaper.toolbar, paper, 3.0)
        }
        assertAtLeast("knob in its ring", BeamSigningOnPaper.knob, BeamSigningOnPaper.frame, 3.0)
    }

    /** On paper both themes read the light roles. */
    @Test
    fun onPaperRolesAreTheLightOnes() {
        assertEquals(RedesignBPaletteLight.inverseSurface, BeamSigningOnPaper.toolbar)
        assertEquals(RedesignBPaletteLight.inverseOnSurface, BeamSigningOnPaper.onToolbar)
        assertEquals(RedesignBPaletteLight.inversePrimary, BeamSigningOnPaper.toolbarDone)
        assertEquals(RedesignBPaletteLight.primary, BeamSigningOnPaper.frame)
        assertEquals(RedesignBPaletteLight.onPrimary, BeamSigningOnPaper.knob)
    }

    private fun assertAtLeast(name: String, first: Color, second: Color, floor: Double) {
        val ratio = contrast(first, second)
        assertTrue("$name: contrast %.2f is below %.1f".format(ratio, floor), ratio >= floor)
    }

    private fun contrast(first: Color, second: Color): Double {
        val lighter = maxOf(first.luminance(), second.luminance()).toDouble()
        val darker = minOf(first.luminance(), second.luminance()).toDouble()
        return (lighter + 0.05) / (darker + 0.05)
    }
}
