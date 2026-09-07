package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class BulkActionBarLayoutTest {

    @Test
    fun `keeps three columns when every label fits its equal column`() {
        assertEquals(
            BulkActionLayout.ThreeColumns,
            bulkActionLayoutFor(
                availableWidth = 360.dp,
                minimumLabelWidths = listOf(76.dp, 68.dp, 52.dp)
            )
        )
    }

    @Test
    fun `keeps three columns when only a wrappable label exceeds the column`() {
        // "In Ordner verschieben" is wide as a whole, but its widest word still
        // fits the column, so the label wraps instead of forcing full rows.
        assertEquals(
            BulkActionLayout.ThreeColumns,
            bulkActionLayoutFor(
                availableWidth = 360.dp,
                minimumLabelWidths = listOf(84.dp, 60.dp, 56.dp)
            )
        )
    }

    @Test
    fun `falls back to rows when an unbreakable label cannot fit the column`() {
        assertEquals(
            BulkActionLayout.ThreeRows,
            bulkActionLayoutFor(
                availableWidth = 300.dp,
                minimumLabelWidths = listOf(164.dp, 76.dp, 64.dp)
            )
        )
    }

    @Test
    fun `falls back to rows when equal columns miss the touch target`() {
        assertEquals(
            BulkActionLayout.ThreeRows,
            bulkActionLayoutFor(
                availableWidth = 136.dp,
                minimumLabelWidths = listOf(36.dp, 36.dp, 36.dp)
            )
        )
    }

    @Test
    fun `falls back to rows when there is nothing to measure`() {
        assertEquals(
            BulkActionLayout.ThreeRows,
            bulkActionLayoutFor(
                availableWidth = 360.dp,
                minimumLabelWidths = emptyList()
            )
        )
    }

    @Test
    fun `column width subtracts every gap between the three actions`() {
        // 168dp - 2 * 8dp gap = 152dp, so each column is 50.67dp: above the
        // 48dp touch target, and a 50dp label still fits.
        assertEquals(
            BulkActionLayout.ThreeColumns,
            bulkActionLayoutFor(
                availableWidth = 168.dp,
                minimumLabelWidths = listOf(50.dp, 50.dp, 50.dp)
            )
        )
        assertEquals(
            BulkActionLayout.ThreeRows,
            bulkActionLayoutFor(
                availableWidth = 168.dp,
                minimumLabelWidths = listOf(52.dp, 50.dp, 50.dp)
            )
        )
    }
}
