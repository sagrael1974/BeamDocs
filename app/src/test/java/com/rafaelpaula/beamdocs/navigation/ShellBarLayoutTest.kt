package com.rafaelpaula.beamdocs.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The A/B/C rule of the Redesign B bottom shell (`docs/design.md` -> Large font). Tab widths: at
 * 412 dp a tab beside Scan is (412 - 24 - 10 - 72 - 12) / 4 = 73.5 dp and a full-width tab
 * (412 - 24 - 12) / 4 = 94 dp; at 360 dp a tab beside Scan is 60.5 dp.
 */
class ShellBarLayoutTest {

    @Test
    fun tabWidthsMatchTheBoard() {
        assertEquals(73.5f, shellTabWidthDp(412f - 24f - 10f - 72f), 0.001f)
        assertEquals(94f, shellTabWidthDp(412f - 24f), 0.001f)
        assertEquals(60.5f, shellTabWidthDp(360f - 24f - 10f - 72f), 0.001f)
    }

    @Test
    fun scanSitsBesideThePillWhileEveryLabelFitsBesideIt() {
        assertEquals(ShellBarVariant.ScanBeside, variant(412f, 1f, 73.5f))
        assertEquals(ShellBarVariant.ScanAbove, variant(412f, 1f, 73.6f))
        assertEquals(ShellBarVariant.ScanBeside, variant(360f, 1.3f, 60.5f))
        assertEquals(ShellBarVariant.ScanAbove, variant(360f, 1.3f, 60.6f))
    }

    @Test
    fun scanGoesAboveFromFontScaleOneAndAHalfEvenWhenTheLabelsFit() {
        assertEquals(ShellBarVariant.ScanBeside, variant(412f, 1.49f, 10f))
        assertEquals(ShellBarVariant.ScanAbove, variant(412f, 1.5f, 10f))
        assertEquals(ShellBarVariant.ScanAbove, variant(412f, 2f, 10f))
    }

    @Test
    fun theTabsGoToTwoRowsWhenTheFullWidthPillDoesNotFitThem() {
        assertEquals(ShellBarVariant.ScanAbove, variant(412f, 2f, 94f))
        assertEquals(ShellBarVariant.ScanAboveTwoRows, variant(412f, 2f, 94.1f))
        assertEquals(ShellBarVariant.ScanAboveTwoRows, variant(412f, 1f, 94.1f))
    }

    @Test
    fun aTabNarrowerThanATouchTargetDoesNotFit() {
        // Beside Scan at 300 dp a tab is 45.5 dp; full width it is 66 dp.
        assertEquals(ShellBarVariant.ScanAbove, variant(300f, 1f, 10f))
        // Full width at 200 dp a tab is 41 dp.
        assertEquals(ShellBarVariant.ScanAboveTwoRows, variant(200f, 1f, 10f))
    }

    @Test
    fun onlyTheWidestLabelDecides() {
        val layout = shellBarLayoutFor(412f, 1f, listOf(20f, 30f, 73.6f, 40f))
        assertEquals(ShellBarVariant.ScanAbove, layout.variant)
    }

    @Test
    fun scanOverhangAndListEndFollowTheVariant() {
        val beside = ShellBarLayout(ShellBarVariant.ScanBeside)
        assertEquals(0f, beside.scanOverhangDp, 0f)
        assertEquals(16f, beside.listEndPaddingDp, 0f)
        listOf(ShellBarVariant.ScanAbove, ShellBarVariant.ScanAboveTwoRows).forEach { variant ->
            val above = ShellBarLayout(variant)
            assertEquals(84f, above.scanOverhangDp, 0f)
            assertEquals(100f, above.listEndPaddingDp, 0f)
        }
    }

    private fun variant(width: Float, fontScale: Float, widest: Float): ShellBarVariant =
        shellBarLayoutFor(width, fontScale, listOf(widest, 1f, 1f, 1f)).variant
}
