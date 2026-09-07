package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class BottomNavLabelPolicyTest {

    @Test
    fun `four columns are used when every destination fits`() {
        assertEquals(
            BottomNavLayout.FourColumns,
            bottomNavLayoutFor(
                singleColumnLabelWidth = 52.dp,
                twoColumnLabelWidth = 110.dp,
                fullRowLabelWidth = 220.dp,
                labelWidths = listOf(30.dp, 40.dp, 48.dp, 45.dp)
            )
        )
    }

    @Test
    fun `two rows retain every label when one does not fit in four columns`() {
        assertEquals(
            BottomNavLayout.TwoByTwo,
            bottomNavLayoutFor(
                singleColumnLabelWidth = 52.dp,
                twoColumnLabelWidth = 110.dp,
                fullRowLabelWidth = 220.dp,
                labelWidths = listOf(30.dp, 40.dp, 45.dp, 66.dp)
            )
        )
    }

    @Test
    fun `full width rows are the labelled fallback at an extreme font scale`() {
        assertEquals(
            BottomNavLayout.FullWidthRows,
            bottomNavLayoutFor(
                singleColumnLabelWidth = 30.dp,
                twoColumnLabelWidth = 70.dp,
                fullRowLabelWidth = 150.dp,
                labelWidths = listOf(60.dp, 72.dp, 55.dp, 120.dp)
            )
        )
    }

    @Test
    fun `no destinations means nothing to label`() {
        assertEquals(
            BottomNavLayout.FullWidthRows,
            bottomNavLayoutFor(
                singleColumnLabelWidth = 200.dp,
                twoColumnLabelWidth = 200.dp,
                fullRowLabelWidth = 200.dp,
                labelWidths = emptyList()
            )
        )
    }

    @Test
    fun `label budget follows the measured column width`() {
        assertEquals(
            100.dp - 12.dp,
            bottomNavLabelAvailableWidth(
                navPillInnerWidth = 400.dp,
                columnCount = 4
            )
        )
    }

    @Test
    fun `two column layout doubles the available label width`() {
        assertEquals(
            200.dp - 12.dp,
            bottomNavLabelAvailableWidth(
                navPillInnerWidth = 400.dp,
                columnCount = 2
            )
        )
    }

    @Test
    fun `available width never goes negative on a very narrow shell`() {
        assertEquals(
            Dp.Hairline,
            bottomNavLabelAvailableWidth(
                navPillInnerWidth = 16.dp,
                columnCount = 4
            )
        )
    }
}
