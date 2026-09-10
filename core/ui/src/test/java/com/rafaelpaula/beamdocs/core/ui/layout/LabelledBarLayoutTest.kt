package com.rafaelpaula.beamdocs.core.ui.layout

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The shared label-fit rule. The navigation shell and the detail dock both read
 * it, so the whole decision table is pinned here — including the touch-target
 * floor only the dock uses.
 */
class LabelledBarLayoutTest {

    @Test
    fun `one row is used when every label fits its column`() {
        assertEquals(
            BeamLabelledBarLayout.SingleRow,
            beamLabelledBarLayoutFor(
                barInnerWidth = 256.dp,
                labelWidths = listOf(30.dp, 40.dp, 48.dp, 45.dp)
            )
        )
    }

    @Test
    fun `two rows retain every label when one does not fit in four columns`() {
        assertEquals(
            BeamLabelledBarLayout.TwoRows,
            beamLabelledBarLayoutFor(
                barInnerWidth = 256.dp,
                labelWidths = listOf(30.dp, 40.dp, 45.dp, 66.dp)
            )
        )
    }

    @Test
    fun `a row per item is the labelled fallback at an extreme font scale`() {
        assertEquals(
            BeamLabelledBarLayout.RowPerItem,
            beamLabelledBarLayoutFor(
                barInnerWidth = 168.dp,
                labelWidths = listOf(60.dp, 72.dp, 55.dp, 120.dp)
            )
        )
    }

    @Test
    fun `no actions means nothing to label`() {
        assertEquals(
            BeamLabelledBarLayout.RowPerItem,
            beamLabelledBarLayoutFor(
                barInnerWidth = 800.dp,
                labelWidths = emptyList()
            )
        )
    }

    @Test
    fun `the widest label decides, not the average`() {
        assertEquals(
            BeamLabelledBarLayout.TwoRows,
            beamLabelledBarLayoutFor(
                barInnerWidth = 256.dp,
                labelWidths = listOf(10.dp, 10.dp, 10.dp, 60.dp)
            )
        )
    }

    @Test
    fun `a column under the touch-target floor is rejected even when the label fits`() {
        // 4 columns of 40dp hold a 20dp label comfortably, but nothing that
        // narrow is a usable target.
        assertEquals(
            BeamLabelledBarLayout.TwoRows,
            beamLabelledBarLayoutFor(
                barInnerWidth = 160.dp,
                labelWidths = List(4) { 20.dp },
                minimumItemWidth = 48.dp
            )
        )
    }

    @Test
    fun `without a floor the same bar keeps one row`() {
        assertEquals(
            BeamLabelledBarLayout.SingleRow,
            beamLabelledBarLayoutFor(
                barInnerWidth = 160.dp,
                labelWidths = List(4) { 20.dp }
            )
        )
    }

    @Test
    fun `row counts follow the layout`() {
        assertEquals(1, beamLabelledBarRowCount(BeamLabelledBarLayout.SingleRow, itemCount = 4))
        assertEquals(2, beamLabelledBarRowCount(BeamLabelledBarLayout.TwoRows, itemCount = 4))
        assertEquals(4, beamLabelledBarRowCount(BeamLabelledBarLayout.RowPerItem, itemCount = 4))
    }

    @Test
    fun `label budget follows the measured column width`() {
        assertEquals(
            100.dp - 12.dp,
            beamLabelAvailableWidth(barInnerWidth = 400.dp, columnCount = 4)
        )
    }

    @Test
    fun `two column layout doubles the available label width`() {
        assertEquals(
            200.dp - 12.dp,
            beamLabelAvailableWidth(barInnerWidth = 400.dp, columnCount = 2)
        )
    }

    @Test
    fun `available width never goes negative on a very narrow bar`() {
        assertEquals(
            Dp.Hairline,
            beamLabelAvailableWidth(barInnerWidth = 16.dp, columnCount = 4)
        )
    }
}
