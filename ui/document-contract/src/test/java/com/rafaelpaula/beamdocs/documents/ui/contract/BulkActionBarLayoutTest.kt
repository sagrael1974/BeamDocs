package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * AC1(a) of slice 2.3b: the column/row boundary of the selection bar in Redesign B, with numeric
 * inputs pinned before the implementation. A 412 dp window leaves 412 - 2 x 12 (side margins)
 * - 2 x 8 (pill padding) = 372 dp inside the pill, and three columns 6 dp apart are
 * (372 - 2 x 6) / 3 = 120 dp each. A label's minimum width is its widest word plus the button's
 * 2 x 4 dp padding.
 */
class BulkActionBarLayoutTest {

    @Test
    fun `the pinned geometry tokens`() {
        assertEquals(12.dp, BeamUi.shellEdgeMargin)
        assertEquals(8.dp, BeamUi.selectionBarPadding)
        assertEquals(6.dp, BeamUi.selectionBarActionGap)
        assertEquals(48.dp, BeamUi.minTouchTarget)
    }

    @Test
    fun `at 412 dp a widest word exactly as wide as the column keeps three columns`() {
        assertEquals(
            BulkActionLayout.ThreeColumns,
            bulkActionLayoutFor(availableWidth = 372.dp, minimumLabelWidths = listOf(120.dp, 60.dp, 56.dp))
        )
    }

    @Test
    fun `at 412 dp a widest word one dp wider than the column switches to rows`() {
        assertEquals(
            BulkActionLayout.ThreeRows,
            bulkActionLayoutFor(availableWidth = 372.dp, minimumLabelWidths = listOf(121.dp, 60.dp, 56.dp))
        )
    }

    @Test
    fun `any one label decides`() {
        assertEquals(
            BulkActionLayout.ThreeRows,
            bulkActionLayoutFor(availableWidth = 372.dp, minimumLabelWidths = listOf(40.dp, 40.dp, 121.dp))
        )
    }

    @Test
    fun `a column narrower than the touch target switches to rows even when the words fit`() {
        // (153 - 12) / 3 = 47 dp per column.
        assertEquals(
            BulkActionLayout.ThreeRows,
            bulkActionLayoutFor(availableWidth = 153.dp, minimumLabelWidths = listOf(20.dp, 20.dp, 20.dp))
        )
        // (156 - 12) / 3 = 48 dp per column.
        assertEquals(
            BulkActionLayout.ThreeColumns,
            bulkActionLayoutFor(availableWidth = 156.dp, minimumLabelWidths = listOf(48.dp, 20.dp, 20.dp))
        )
    }

    @Test
    fun `falls back to rows when there is nothing to measure`() {
        assertEquals(
            BulkActionLayout.ThreeRows,
            bulkActionLayoutFor(availableWidth = 372.dp, minimumLabelWidths = emptyList())
        )
    }
}
