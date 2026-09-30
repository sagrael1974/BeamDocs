package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.luminance
import com.rafaelpaula.beamdocs.core.ui.components.BeamCountBadgeVariant
import com.rafaelpaula.beamdocs.core.ui.components.countBadgeColors
import org.junit.Assert.assertTrue
import org.junit.Test

class CountBadgeContrastTest {
    @Test
    fun countTextReachesAaInBothVariantsAndThemes() {
        listOf("light" to BeamPaletteLight, "dark" to BeamPaletteDark).forEach { (theme, palette) ->
            BeamCountBadgeVariant.entries.forEach { variant ->
                val colors = palette.countBadgeColors(variant)
                val lighter = maxOf(colors.first.luminance(), colors.second.luminance()).toDouble()
                val darker = minOf(colors.first.luminance(), colors.second.luminance()).toDouble()
                val ratio = (lighter + 0.05) / (darker + 0.05)
                assertTrue("$theme $variant count contrast must reach 4.5, was $ratio", ratio >= 4.5)
            }
        }
    }
}
