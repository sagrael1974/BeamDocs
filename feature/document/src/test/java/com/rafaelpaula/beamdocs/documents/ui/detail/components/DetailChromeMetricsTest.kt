package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bottom chrome is a cross-feature contract: the detail rail, the opening
 * placeholder and the in-place signing action bar all measure themselves from
 * these three functions. They are pure `fontScale -> Dp` (or -> Boolean), so the
 * whole table is worth pinning.
 */
class DetailChromeMetricsTest {

    @Test
    fun `rail shell grows once large text is in play`() {
        val cases = mapOf(
            0.85f to BeamUi.bottomNavShellHeight,
            1.0f to BeamUi.bottomNavShellHeight,
            1.5f to BeamUi.bottomNavShellHeight,
            1.69f to BeamUi.bottomNavShellHeight,
            1.7f to BeamUi.bottomNavLargeTextShellHeight,
            2.0f to BeamUi.bottomNavLargeTextShellHeight
        )

        cases.forEach { (fontScale, expected) ->
            assertEquals(
                "Rail shell height at font scale $fontScale",
                expected,
                detailBottomRailShellHeight(fontScale)
            )
        }
    }

    @Test
    fun `signing reserves the dock, both gaps and the rail`() {
        listOf(1.0f, 1.7f, 2.0f).forEach { fontScale ->
            assertEquals(
                "Signing bottom chrome at font scale $fontScale",
                DetailCollapsedOcrDockSlotHeight +
                    BeamUi.space12 +
                    detailBottomRailShellHeight(fontScale) +
                    BeamUi.space12,
                detailSigningBottomChromeHeight(fontScale)
            )
        }
    }

    @Test
    fun `signing chrome is taller under large text`() {
        assertTrue(
            detailSigningBottomChromeHeight(2.0f) > detailSigningBottomChromeHeight(1.0f)
        )
    }

    @Test
    fun `dock labels need room for every label and a touch target`() {
        val labels = List(4) { 60.dp }

        // 4 * 60dp + 3 * 6dp gap = 258dp is the exact fit.
        assertTrue(showLabels(availableWidth = 258.dp, labelWidths = labels))
        assertFalse(showLabels(availableWidth = 257.dp, labelWidths = labels))
    }

    @Test
    fun `dock labels are dropped when an action would fall under the touch target`() {
        val labels = List(4) { 20.dp }

        // Labels fit, but 4 * 48dp + 3 * 6dp = 210dp is the touch-target floor.
        assertTrue(showLabels(availableWidth = 210.dp, labelWidths = labels))
        assertFalse(showLabels(availableWidth = 209.dp, labelWidths = labels))
    }

    @Test
    fun `the widest label decides, not the average`() {
        assertFalse(
            showLabels(
                availableWidth = 258.dp,
                labelWidths = listOf(10.dp, 10.dp, 10.dp, 90.dp)
            )
        )
    }

    @Test
    fun `largest font scale and empty labels always hide labels`() {
        assertFalse(
            showLabels(availableWidth = 1000.dp, labelWidths = List(4) { 20.dp }, fontScale = 2f)
        )
        assertFalse(showLabels(availableWidth = 1000.dp, labelWidths = emptyList()))
    }

    private fun showLabels(
        availableWidth: Dp,
        labelWidths: List<Dp>,
        fontScale: Float = 1f
    ): Boolean =
        shouldShowDetailDockLabels(
            availableWidth = availableWidth,
            labelWidths = labelWidths,
            fontScale = fontScale
        )
}
