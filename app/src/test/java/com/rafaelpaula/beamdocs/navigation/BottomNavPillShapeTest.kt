package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pill clips its destinations, so its corner radius has to leave room for
 * the selected item's own rounded highlight. A capsule does that only while the
 * pill is one row high.
 */
class BottomNavPillShapeTest {

    @Test
    fun oneRowPillIsACapsule() {
        val radius = pillCornerRadius(BeamLabelledBarLayout.SingleRow, SingleRowPillHeight)

        assertEquals(SingleRowPillHeight / 2f, radius, Tolerance)
    }

    @Test
    fun twoRowPillLeavesTheSelectedItemCornerUnclipped() {
        val radius = pillCornerRadius(BeamLabelledBarLayout.TwoRows, TwoRowPillHeight)

        assertTrue(itemCornerFitsInside(radius))
    }

    @Test
    fun rowPerItemPillLeavesTheSelectedItemCornerUnclipped() {
        val radius = pillCornerRadius(BeamLabelledBarLayout.RowPerItem, RowPerItemPillHeight)

        assertTrue(itemCornerFitsInside(radius))
    }

    /** Why the taller pill cannot stay a capsule: this is the reported defect. */
    @Test
    fun aCapsuleAsTallAsTwoRowsWouldClipTheSelectedItemCorner() {
        assertFalse(itemCornerFitsInside(TwoRowPillHeight / 2f))
    }

    private fun pillCornerRadius(layout: BeamLabelledBarLayout, pillHeight: Float): Float {
        val shape: RoundedCornerShape = bottomNavPillShape(layout)
        return shape.topStart.toPx(Size(PillWidth, pillHeight), Density(1f))
    }

    /**
     * The item's rounded corner stays inside the pill's corner arc when the
     * distance between the two arc centres plus the item radius does not exceed
     * the pill radius.
     */
    private fun itemCornerFitsInside(pillRadius: Float): Boolean {
        val itemRadius = BeamUi.bottomNavNestedCornerRadius.value
        val centreDistance = hypot(
            pillRadius - (HorizontalInset + itemRadius),
            pillRadius - (VerticalInset + itemRadius)
        )
        return centreDistance + itemRadius <= pillRadius + Tolerance
    }

    private companion object {
        const val PillWidth = 320f
        const val SingleRowPillHeight = 48f
        const val TwoRowPillHeight = 100f
        const val RowPerItemPillHeight = 204f
        const val Tolerance = 0.01f
        val HorizontalInset = BeamUi.space4.value
        val VerticalInset = 2.dp.value
    }
}
