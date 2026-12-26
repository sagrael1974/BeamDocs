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
 * papers. Disabled content has no floor. Since wypelnij-b B also its windows: the text panel, the
 * signature sources, the cards under the page and the exit question.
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
    fun textOnTheEditorsWindowsReaches45() {
        modes.forEach { (mode, p) ->
            // The dialogs' and sheets' container, `BeamDialogTokens.container`, which the field fills itself with.
            val window = if (p.isDark) p.surfaceRaised else p.surface
            listOf(
                "text on a card" to (p.text to p.surface),
                "second text on a card" to (p.textSub to p.surface),
                "typed text in the field" to (p.text to window),
                "sheet and question text" to (p.textSub to window),
                "Done, Save and Back" to (p.onPrimary to p.primary),
                "Discard" to (p.danger to p.dangerCont),
                "source label" to (p.text to p.bg),
                "emphasized source label" to (p.onPrimaryCont to p.primaryCont)
            ).forEach { (name, pair) -> assertAtLeast("$mode $name", pair.first, pair.second, 4.5) }
        }
    }

    @Test
    fun iconsAndEdgesOfTheEditorsWindowsReach3() {
        modes.forEach { (mode, p) ->
            val window = if (p.isDark) p.surfaceRaised else p.surface
            listOf(
                "Cancel's outline on the card" to (p.outlineStrong to p.surface),
                "Keep editing's outline" to (p.outlineStrong to window),
                "focused field's outline" to (p.focusedBorder to window),
                "unchecked box" to (p.outlineStrong to p.surface),
                "checked box" to (p.primary to p.surface),
                "check mark" to (p.onPrimary to p.primary),
                "note icon" to (p.textSub to p.surface),
                "source icon" to (p.onPrimaryCont to p.primaryCont),
                "emphasized source icon" to (p.onPrimary to p.primary),
                "unavailable icon" to ((if (p.isDark) p.onErrorCont else p.error) to p.errorCont)
            ).forEach { (name, pair) -> assertAtLeast("$mode $name", pair.first, pair.second, 3.0) }
        }
    }

    @Test
    fun iconsOnTheEditorsSurfacesReach3() {
        modes.forEach { (mode, p) ->
            assertAtLeast("$mode Close on its button", p.iconPrimary, p.surface, 3.0)
            assertAtLeast("$mode armed tool icon on its pill", p.bottomNavSelectedContent, p.bottomNavSelectedContainer, 3.0)
        }
        assertAtLeast("element toolbar icons", BeamSigningOnPaper.onToolbar, BeamSigningOnPaper.toolbar, 3.0)
    }

    @Test
    fun theSelectionFrameAndTheToolbarStandOutOnBothPapers() {
        listOf("light" to RedesignBColor.light, "dark" to RedesignBColor.dark).forEach { (mode, roles) ->
            val paper = roles.getValue("document-paper")
            assertAtLeast("$mode paper: frame", BeamSigningOnPaper.frame, paper, 3.0)
            assertAtLeast("$mode paper: toolbar edge", BeamSigningOnPaper.toolbarEdge, paper, 3.0)
        }
        assertAtLeast("knob in its ring", BeamSigningOnPaper.knob, BeamSigningOnPaper.frame, 3.0)
    }

    /** On paper both themes read the light roles. */
    @Test
    fun onPaperRolesAreTheLightOnes() {
        assertEquals(RedesignBPaletteLight.surface, BeamSigningOnPaper.toolbar)
        assertEquals(RedesignBPaletteLight.primary, BeamSigningOnPaper.onToolbar)
        assertEquals(RedesignBPaletteLight.primary, BeamSigningOnPaper.toolbarEdge)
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
