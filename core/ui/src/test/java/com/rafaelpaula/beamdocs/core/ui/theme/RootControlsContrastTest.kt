package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * S3-B2a (A6): every role pair the Dokumenty root controls draw, in Redesign B, light and dark.
 * Text 4.5:1, functional icons 3:1 (`BeamDocs_UI_System.md`), and the selected chip's container
 * against the idle chip and against the page 3:1, because that contrast alone carries the state
 * (WCAG 1.4.1). Named owner exceptions, not asserted: `disabledContent` (`text-disabled` has no floor)
 * and the idle chip outline (decorative; `docs/design.md`, the D4c list).
 */
class RootControlsContrastTest {

    private val modes = listOf("light" to RedesignBPaletteLight, "dark" to RedesignBPaletteDark)

    @Test
    fun textOnTheRootControlsReaches45() {
        modes.forEach { (mode, p) ->
            val pairs = listOf(
                "title on page" to (p.text to p.bg),
                "count line on page" to (p.textSub to p.bg),
                "idle chip label on surface" to (p.text to p.surface),
                "idle chip count on surface" to (p.textSub to p.surface),
                "selected segment label on its pill" to (p.text to p.surface),
                "segment count on its pill" to (p.textSub to p.surface),
                "unselected segment label and count on the track" to (p.textSub to p.surfaceLow),
                "selected chip label and count on primary" to (p.onPrimary to p.primary)
            )
            pairs.forEach { (name, pair) -> assertAtLeast("$mode $name", pair.first, pair.second, 4.5) }
        }
    }

    @Test
    fun theSelectedChipLabelKeepsItsThinMargin() {
        // Measured on sheet P6: 6.70 light, 4.61 dark. The dark margin is thin, so it is pinned.
        assertAtLeast("light label on primary", RedesignBPaletteLight.onPrimary, RedesignBPaletteLight.primary, 4.5)
        assertAtLeast("dark label on primary", RedesignBPaletteDark.onPrimary, RedesignBPaletteDark.primary, 4.5)
    }

    @Test
    fun functionalIconsReach3() {
        modes.forEach { (mode, p) ->
            assertAtLeast("$mode round button icon on surface", p.iconPrimary, p.surface, 3.0)
            assertAtLeast("$mode selected star (onPrimary) on primary", p.onPrimary, p.primary, 3.0)
        }
    }

    @Test
    fun theSelectedChipStandsOutFromTheIdleChipAndThePage() {
        // P6: 6.70 against the idle chip and 6.14 against the page in light; 3.81 and 4.16 in dark.
        modes.forEach { (mode, p) ->
            assertAtLeast("$mode selected container vs idle chip", p.primary, p.surface, 3.0)
            assertAtLeast("$mode selected container vs page", p.primary, p.bg, 3.0)
        }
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
