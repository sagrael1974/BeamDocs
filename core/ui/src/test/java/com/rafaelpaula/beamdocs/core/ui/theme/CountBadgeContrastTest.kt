package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class CountBadgeContrastTest {
    @Test
    fun countTextReachesAaInBothVariantsAndThemes() {
        listOf("light" to BeamPaletteLight, "dark" to BeamPaletteDark).forEach { (theme, palette) ->
            listOf(
                "primary" to (palette.primary to palette.onPrimary),
                "secondary" to (palette.secondary to palette.onSecondary)
            ).forEach { (variant, colors) ->
                val lighter = maxOf(colors.first.luminance(), colors.second.luminance()).toDouble()
                val darker = minOf(colors.first.luminance(), colors.second.luminance()).toDouble()
                val ratio = (lighter + 0.05) / (darker + 0.05)
                assertTrue("$theme $variant count contrast must reach 4.5, was $ratio", ratio >= 4.5)
            }
        }
    }
}
