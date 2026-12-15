package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bottom chrome is a cross-feature contract: the detail rail, the opening
 * placeholder, the snackbar and the in-place signing action bar all measure
 * themselves from these functions. They are pure, so the whole table is worth
 * pinning — including the dock layout, which now decides the height.
 */
class DetailChromeMetricsTest {

    @Test
    fun `one row keeps the height the dock always had`() {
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
                detailBottomRailShellHeight(fontScale, BeamLabelledBarLayout.SingleRow)
            )
        }
    }

    @Test
    fun `two rows cost a second row and the gap between them`() {
        listOf(1.0f, 2.0f).forEach { fontScale ->
            val oneRow = detailBottomRailShellHeight(fontScale, BeamLabelledBarLayout.SingleRow)
            assertEquals(
                "Two-row rail at font scale $fontScale",
                oneRow * 2 + BeamUi.space4,
                detailBottomRailShellHeight(fontScale, BeamLabelledBarLayout.TwoRows)
            )
        }
    }

    @Test
    fun `signing reserves the OCR dock, the gap, the capsule and its margin`() {
        listOf(1.0f, 1.7f, 2.0f).forEach { fontScale ->
            listOf(BeamLabelledBarLayout.SingleRow, BeamLabelledBarLayout.TwoRows).forEach { layout ->
                listOf(DetailOcrRowMinHeight, 96.dp).forEach { ocrSlot ->
                    assertEquals(
                        "Signing bottom chrome at font scale $fontScale, layout $layout, OCR slot $ocrSlot",
                        ocrSlot +
                            BeamUi.space8 +
                            detailBottomRailShellHeight(fontScale, layout) + BeamUi.space8 * 2 +
                            BeamUi.space20,
                        detailSigningBottomChromeHeight(fontScale, layout, ocrSlot)
                    )
                }
            }
        }
    }

    /** Scope F33: 80 dp at least on one row, the rows plus 8 dp padding otherwise; radius 40 / 28 dp. */
    @Test
    fun `the capsule holds its rows inside its padding and never drops under 80 dp`() {
        listOf(1.0f, 1.7f, 2.0f).forEach { fontScale ->
            listOf(BeamLabelledBarLayout.SingleRow, BeamLabelledBarLayout.TwoRows).forEach { layout ->
                val rows = detailBottomRailShellHeight(fontScale, layout)
                assertEquals(maxOf(rows + 16.dp, 80.dp), detailDockCapsuleHeight(fontScale, layout))
            }
        }
        assertEquals(80.dp, DetailDockMinHeight)
        assertEquals(40.dp, DetailDockRadius)
        assertEquals(28.dp, DetailDockTwoRowRadius)
        assertEquals(12.dp, DetailDockSideMargin)
        assertEquals(20.dp, DetailDockBottomMargin)
    }

    @Test
    fun `the OCR dock sits 8 dp above the rail`() {
        assertEquals(8.dp, DetailOcrDockToRailGap)
    }

    /**
     * The slot is the OCR row's 60 dp (board `B-Podglad`) while a two-line label fits in
     * it, and grows with the label's line height once it does not - so a wrapped label
     * never overlaps the dock and the signing reserve grows with it.
     */
    @Test
    fun `the OCR slot holds a two-line label and never shrinks below the 60 dp row`() {
        assertEquals(60.dp, DetailOcrRowMinHeight)
        assertEquals(60.dp, detailOcrDockSlotHeight(chipLineHeight = 16.dp))
        assertEquals(60.dp, detailOcrDockSlotHeight(chipLineHeight = 20.dp))
        // 2 lines of 40 dp, 4 dp above and below, 8 dp of slack (the formula before the B row).
        assertEquals(96.dp, detailOcrDockSlotHeight(chipLineHeight = 40.dp))
        assertTrue(
            detailSigningBottomChromeHeight(2.0f, ocrDockSlotHeight = 96.dp) >
                detailSigningBottomChromeHeight(2.0f)
        )
    }

    @Test
    fun `signing chrome is taller under large text and under a reflowed dock`() {
        assertTrue(
            detailSigningBottomChromeHeight(2.0f) > detailSigningBottomChromeHeight(1.0f)
        )
        assertTrue(
            detailSigningBottomChromeHeight(1.0f, BeamLabelledBarLayout.TwoRows) >
                detailSigningBottomChromeHeight(1.0f, BeamLabelledBarLayout.SingleRow)
        )
    }

    @Test
    fun `a dock that holds four labels stays on one row`() {
        assertEquals(
            BeamLabelledBarLayout.SingleRow,
            detailDockLayoutFor(railInnerWidth = 336.dp, labelWidths = List(4) { 60.dp })
        )
    }

    @Test
    fun `a label that no longer fits reflows the dock instead of disappearing`() {
        assertEquals(
            BeamLabelledBarLayout.TwoRows,
            detailDockLayoutFor(
                railInnerWidth = 336.dp,
                labelWidths = listOf(40.dp, 40.dp, 40.dp, 80.dp)
            )
        )
    }

    @Test
    fun `an action under the touch-target floor reflows the dock too`() {
        assertEquals(
            BeamLabelledBarLayout.TwoRows,
            detailDockLayoutFor(railInnerWidth = 160.dp, labelWidths = List(4) { 20.dp })
        )
    }

    @Test
    fun `two rows are the last layout the dock uses`() {
        // Nothing fits, not even two columns: the dock still reflows to two rows
        // and lets the label wrap rather than dropping to a row per action.
        assertEquals(
            BeamLabelledBarLayout.TwoRows,
            detailDockLayoutFor(railInnerWidth = 120.dp, labelWidths = List(4) { 200.dp })
        )
        assertEquals(
            BeamLabelledBarLayout.TwoRows,
            detailDockLayoutFor(railInnerWidth = 120.dp, labelWidths = emptyList())
        )
    }

    @Test
    fun `the rail's inner width is the window minus the capsule's margins and padding, capped`() {
        assertEquals(
            360.dp - BeamUi.space12 * 2 - BeamUi.space8 * 2,
            detailRailInnerWidth(360.dp)
        )
        assertEquals(
            "A tablet-width window is capped by the shell's own maximum",
            DetailBottomRailMaxWidth - BeamUi.space8 * 2,
            detailRailInnerWidth(1000.dp)
        )
        assertEquals(
            "A window narrower than its own margins never yields a negative width",
            Dp.Hairline,
            detailRailInnerWidth(8.dp)
        )
    }
}
