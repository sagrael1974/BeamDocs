package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertEquals
import org.junit.Test

class BottomNavLabelPolicyTest {

    private val compactPolicy = BeamUi.adaptivePolicyFor(width = 390.dp, fontScale = 1f)
    private val extremePolicy = BeamUi.adaptivePolicyFor(width = 390.dp, fontScale = 2f)

    @Test
    fun `labels stay visible when every destination fits`() {
        assertEquals(
            true,
            shouldShowBottomNavLabels(
                availableLabelWidth = 52.dp,
                labelWidths = listOf(30.dp, 40.dp, 48.dp, 45.dp),
                policy = compactPolicy
            )
        )
    }

    @Test
    fun `one oversized label drops the labels for the whole bar instead of clipping`() {
        assertEquals(
            false,
            shouldShowBottomNavLabels(
                availableLabelWidth = 52.dp,
                // "Einstellungen" is the destination that does not fit.
                labelWidths = listOf(30.dp, 40.dp, 45.dp, 66.dp),
                policy = compactPolicy
            )
        )
    }

    @Test
    fun `extreme font scale is icon-priority regardless of measured width`() {
        assertEquals(
            false,
            shouldShowBottomNavLabels(
                availableLabelWidth = 200.dp,
                labelWidths = listOf(10.dp, 10.dp, 10.dp, 10.dp),
                policy = extremePolicy
            )
        )
    }

    @Test
    fun `no destinations means nothing to label`() {
        assertEquals(
            false,
            shouldShowBottomNavLabels(
                availableLabelWidth = 200.dp,
                labelWidths = emptyList(),
                policy = compactPolicy
            )
        )
    }

    @Test
    fun `narrow items are capped by the selected container width`() {
        // Slot is wider than the container the label is laid out in, so the cap
        // and not the slot decides the budget.
        assertEquals(
            BeamUi.bottomNavSelectedItemWidth - BeamUi.space6 * 2,
            bottomNavLabelAvailableWidth(
                navPillInnerWidth = 400.dp,
                destinationCount = 4,
                useWideItems = false
            )
        )
    }

    @Test
    fun `wide items use the full slot width`() {
        assertEquals(
            100.dp - BeamUi.space6 * 2,
            bottomNavLabelAvailableWidth(
                navPillInnerWidth = 400.dp,
                destinationCount = 4,
                useWideItems = true
            )
        )
    }

    @Test
    fun `available width never goes negative on a very narrow shell`() {
        assertEquals(
            Dp.Hairline,
            bottomNavLabelAvailableWidth(
                navPillInnerWidth = 16.dp,
                destinationCount = 4,
                useWideItems = true
            )
        )
    }
}
