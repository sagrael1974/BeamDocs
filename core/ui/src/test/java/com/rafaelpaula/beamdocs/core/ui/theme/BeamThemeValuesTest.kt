package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The theme switch picks one set of values per design and mode (F4a, AC1 and AC2). These tests hold the
 * pick itself; `BeamDesignThemeInstrumentedTest` holds that `ScannerAppTheme` applies it.
 */
class BeamThemeValuesTest {

    @Test
    fun quietProfessionalPicksTheShippedValuesInBothModes() {
        val light = beamThemeValues(BeamDesign.QuietProfessional, dark = false)
        assertSame(LightColorScheme, light.colorScheme)
        assertSame(AppTypography, light.typography)
        assertSame(BeamShapes, light.shapes)
        assertSame(BeamPaletteLight, light.palette)

        val dark = beamThemeValues(BeamDesign.QuietProfessional, dark = true)
        assertSame(DarkColorScheme, dark.colorScheme)
        assertSame(AppTypography, dark.typography)
        assertSame(BeamShapes, dark.shapes)
        assertSame(BeamPaletteDark, dark.palette)
    }

    @Test
    fun redesignBPicksItsValuesInBothModes() {
        val light = beamThemeValues(BeamDesign.RedesignB, dark = false)
        assertSame(RedesignBLightColorScheme, light.colorScheme)
        assertSame(RedesignBType.typography, light.typography)
        assertSame(RedesignBShapes, light.shapes)
        assertSame(RedesignBPaletteLight, light.palette)

        val dark = beamThemeValues(BeamDesign.RedesignB, dark = true)
        assertSame(RedesignBDarkColorScheme, dark.colorScheme)
        assertSame(RedesignBType.typography, dark.typography)
        assertSame(RedesignBShapes, dark.shapes)
        assertSame(RedesignBPaletteDark, dark.palette)
    }

    @Test
    fun theModeRuleOfBeamColorsAgreesWithEverySchemeOfTheSwitch() {
        BeamDesign.entries.forEach { design ->
            listOf(false, true).forEach { dark ->
                val values = beamThemeValues(design, dark)
                assertEquals(
                    "$design dark=$dark: surface.luminance() < 0.5 must equal the mode",
                    dark,
                    values.colorScheme.surface.luminance() < 0.5f
                )
                assertEquals("$design dark=$dark: palette.isDark", dark, values.palette.isDark)
            }
        }
    }

    @Test
    fun quietProfessionalSnackbarKeepsTodaysFourValues() {
        listOf(false, true).forEach { dark ->
            val palette = beamThemeValues(BeamDesign.QuietProfessional, dark).palette
            assertEquals(
                BeamSnackbarColors(palette.surfaceRaised, palette.text, palette.primary, palette.textSub),
                beamSnackbarColors(BeamDesign.QuietProfessional, dark, palette)
            )
        }
    }

    @Test
    fun redesignBSnackbarReadsTheFourRolesOfItsMode() {
        val light = beamThemeValues(BeamDesign.RedesignB, dark = false).palette
        assertEquals(
            BeamSnackbarColors(Color(0xFF0B1640), Color(0xFFFFFFFF), Color(0xFF4F8BFF), Color(0xFFA9B8E6)),
            beamSnackbarColors(BeamDesign.RedesignB, dark = false, palette = light)
        )
        val dark = beamThemeValues(BeamDesign.RedesignB, dark = true).palette
        assertEquals(
            BeamSnackbarColors(Color(0xFFE8EBF2), Color(0xFF0B1530), Color(0xFF1D4ED8), Color(0xFF3E4A66)),
            beamSnackbarColors(BeamDesign.RedesignB, dark = true, palette = dark)
        )
    }

    @Test
    fun quietProfessionalPrimaryLabelIsItsSchemePrimaryInBothModes() {
        listOf(false, true).forEach { dark ->
            val values = beamThemeValues(BeamDesign.QuietProfessional, dark)
            assertEquals("dark=$dark", values.colorScheme.primary, values.palette.primaryLabel)
        }
    }

    @Test
    fun redesignBPrimaryLabelIsTheLabelRoleOfItsModeNotTheFill() {
        // `primary-label` in docs/design.md -> Redesign B (D4d); dark `primary` #3D6BF0 stays the fill.
        assertEquals(Color(0xFF1D4ED8), beamThemeValues(BeamDesign.RedesignB, dark = false).palette.primaryLabel)
        val dark = beamThemeValues(BeamDesign.RedesignB, dark = true)
        assertEquals(Color(0xFF9DB8FF), dark.palette.primaryLabel)
        assertEquals(Color(0xFF3D6BF0), dark.colorScheme.primary)
    }

    @Test
    fun onPaperStaysTheLightQuietProfessionalPalette() {
        assertSame(BeamPaletteLight, BeamColors.onPaper)
    }
}
