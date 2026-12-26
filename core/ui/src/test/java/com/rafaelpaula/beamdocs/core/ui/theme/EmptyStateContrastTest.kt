package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `puste-stany-b`: every role pair the shared empty state draws in Redesign B, light and dark. Text
 * 4.5:1; the tile's icon, and the drawing's outline and accent on the page, 3:1.
 */
class EmptyStateContrastTest {
    private val modes = listOf("light" to RedesignBPaletteLight, "dark" to RedesignBPaletteDark)

    @Test
    fun textReaches45() {
        modes.forEach { (mode, p) ->
            assertAtLeast("$mode title", p.text, p.bg, 4.5)
            assertAtLeast("$mode body", p.textSub, p.bg, 4.5)
            assertAtLeast("$mode main action", p.onPrimary, p.primary, 4.5)
            assertAtLeast("$mode second action", p.onPrimaryCont, p.primaryCont, 4.5)
        }
    }

    @Test
    fun iconsAndTheDrawingReach3() {
        modes.forEach { (mode, p) ->
            assertAtLeast("$mode neutral tile icon", p.textSub, p.surfaceRaised, 3.0)
            // Start's due-date tile, `dueTileColors`.
            val (tile, ink) = if (p.isDark) p.surface to p.badgeDeadlineContent else p.warningCont to p.onWarningCont
            assertAtLeast("$mode Terminy tile icon", ink, tile, 3.0)
            assertAtLeast("$mode drawing outline", p.iconSecondary, p.bg, 3.0)
            assertAtLeast("$mode drawing accent", p.primaryLabel, p.bg, 3.0)
        }
    }

    private fun assertAtLeast(name: String, first: Color, second: Color, floor: Double) {
        val lighter = maxOf(first.luminance(), second.luminance()).toDouble()
        val darker = minOf(first.luminance(), second.luminance()).toDouble()
        val ratio = (lighter + 0.05) / (darker + 0.05)
        assertTrue("$name: contrast %.2f is below %.1f".format(ratio, floor), ratio >= floor)
    }
}
