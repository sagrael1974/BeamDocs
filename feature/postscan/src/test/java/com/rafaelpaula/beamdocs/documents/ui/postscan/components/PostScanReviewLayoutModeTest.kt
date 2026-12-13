package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewMetrics
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewLayoutMode.SingleColumn
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewLayoutMode.TwoPane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P4-AC1 (F21 matrix): B7's two-pane condition. Window sizes are the configuration's screen size
 * (on API 35+ including the system bars), the keyboard ignored; the body is what the header leaves;
 * the bar is the action bar measured at the form pane's width - one row at 100 % (band 14 + pill 60
 * + band 20), a stack at 200 % (14 + 60 + 12 + 60 + 20).
 */
class PostScanReviewLayoutModeTest {

    @Test
    fun theWindowMustBeAtLeast600WideAndUnder480Tall() {
        assertEquals(SingleColumn, mode(width = 599.dp, height = 479.dp))
        assertEquals(TwoPane, mode(width = 600.dp, height = 479.dp))
        assertEquals(SingleColumn, mode(width = 600.dp, height = 480.dp))
        assertEquals(SingleColumn, mode(width = 599.dp, height = 480.dp))
    }

    @Test
    fun aSplitWindowTooLowForTheFormKeepsTheSingleColumn() {
        // 600 x 200: wide and of compact height, but under the header and the bar 34 dp are left.
        assertEquals(SingleColumn, mode(width = 600.dp, height = 200.dp))
    }

    @Test
    fun aPhoneInLandscapeGetsTwoPanesAt100Percent() {
        assertEquals(TwoPane, mode(width = 914.dp, height = 411.dp))
    }

    @Test
    fun at200PercentTheModeFollowsTheMeasuredBar() {
        val header = HEADER_200
        listOf(STACKED_BAR_200, 200.dp, 260.dp).forEach { bar ->
            val body = 411.dp - header
            val expected = if (body - bar >= BeamReviewMetrics.lowWindowFormMinHeight) TwoPane else SingleColumn
            assertEquals("bar $bar", expected, mode(width = 914.dp, height = 411.dp, header = header, bar = bar))
        }
        assertEquals(TwoPane, mode(width = 914.dp, height = 411.dp, header = header, bar = STACKED_BAR_200))
        assertEquals(SingleColumn, mode(width = 914.dp, height = 411.dp, header = header, bar = 260.dp))
    }

    @Test
    fun theFormKeepsAtLeast96Dp() {
        val body = 300.dp
        assertEquals(TwoPane, postScanReviewLayoutModeFor(914.dp, 411.dp, body, body - 96.dp))
        assertEquals(SingleColumn, postScanReviewLayoutModeFor(914.dp, 411.dp, body, body - 95.dp))
    }

    @Test
    fun whileTheKeyboardIsUpTheModeIsHeld() {
        assertEquals(TwoPane, postScanReviewLayoutModeFor(914.dp, 411.dp, 40.dp, 94.dp, heldMode = TwoPane))
        assertEquals(SingleColumn, postScanReviewLayoutModeFor(914.dp, 411.dp, 339.dp, 94.dp, heldMode = SingleColumn))
    }

    @Test
    fun thePreviewPaneTakes46PercentAndAtLeast280() {
        assertEquals(914f * 0.46f, postScanTwoPanePreviewWidth(914.dp).value, 0.01f)
        assertEquals(280f, postScanTwoPanePreviewWidth(600.dp).value, 0.01f)
    }

    @Test
    fun aLanguageSwitchDecidesTheModeAgain() {
        // The activity handles `locale` itself, so the review stays composed across the switch:
        // a window rejected in one language must be tried again in another, whose bar may fit.
        val memory = PostScanReviewModeMemory()
        val polish = PostScanReviewModeKey(IntSize(2400, 900), 2f, DpSize(914.dp, 411.dp), "pl-PL")
        memory.reject(polish)
        memory.record(polish, SingleColumn)
        assertFalse("the rejected window stays single", memory.mayTryTwoPane(polish, memory.heldMode(polish, isKeyboardUp = false)))
        val german = polish.copy(locales = "de-DE")
        assertNull("no mode held over from the other language", memory.heldMode(german, isKeyboardUp = true))
        assertTrue("another language may split again", memory.mayTryTwoPane(german, memory.heldMode(german, isKeyboardUp = false)))
    }

    private fun mode(width: Dp, height: Dp, header: Dp = HEADER_100, bar: Dp = ROW_BAR_100) =
        postScanReviewLayoutModeFor(
            windowWidth = width,
            windowHeight = height,
            bodyHeight = height - header,
            actionBarHeight = bar
        )

    private companion object {
        val HEADER_100 = 72.dp
        val HEADER_200 = 104.dp
        val ROW_BAR_100 = 94.dp
        val STACKED_BAR_200 = 166.dp
    }
}
