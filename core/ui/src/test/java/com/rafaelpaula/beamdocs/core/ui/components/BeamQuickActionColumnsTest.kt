package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A 340 dp row of three tiles leaves each label (340 - 2 x 8) / 3 - 2 x 8 = 92 dp.
 */
class BeamQuickActionColumnsTest {

    @Test
    fun `three actions share one row when every label fits its tile`() {
        assertEquals(3, columns(actionCount = 3, widestLabel = 92f))
    }

    @Test
    fun `a label wider than its tile keeps the policy grid`() {
        assertEquals(2, columns(actionCount = 3, widestLabel = 92.5f))
    }

    @Test
    fun `two actions share one row as before`() {
        assertEquals(2, columns(actionCount = 2, widestLabel = 40f))
    }

    @Test
    fun `four actions keep the policy grid so none is left alone`() {
        assertEquals(2, columns(actionCount = 4, widestLabel = 40f))
    }

    @Test
    fun `large font keeps the policy grid`() {
        assertEquals(2, columns(actionCount = 3, widestLabel = 40f, isLargeFontScale = true))
    }

    @Test
    fun `a single column policy stays a single column`() {
        assertEquals(1, columns(actionCount = 3, widestLabel = 40f, policyColumns = 1))
    }

    private fun columns(
        actionCount: Int,
        widestLabel: Float,
        policyColumns: Int = 2,
        isLargeFontScale: Boolean = false
    ): Int = beamQuickActionColumns(
        actionCount = actionCount,
        policyColumns = policyColumns,
        isLargeFontScale = isLargeFontScale,
        rowWidth = 340.dp,
        widestLabelWidth = widestLabel.dp
    )
}
