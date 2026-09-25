package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The preview's ceiling follows the measured form: it takes what the form
 * leaves, between the 252 dp floor and 70% of the height above the actions.
 */
class PostScanSmartLayoutTest {

    private val minimum = 252.dp

    @Test
    fun `a short form leaves the preview its full share`() {
        val limit = postScanPreviewHeightLimit(
            availableHeight = 730.dp,
            formHeight = 150.dp,
            minimumPreviewHeight = minimum
        )

        assertEquals(730.dp * POST_SCAN_PREVIEW_HEIGHT_FRACTION, limit)
    }

    @Test
    fun `a longer form takes its room from the preview`() {
        val limit = postScanPreviewHeightLimit(
            availableHeight = 730.dp,
            formHeight = 320.dp,
            minimumPreviewHeight = minimum
        )

        assertEquals(410.dp, limit)
    }

    @Test
    fun `a form that crowds the screen leaves the preview its minimum and the body scrolls`() {
        val limit = postScanPreviewHeightLimit(
            availableHeight = 500.dp,
            formHeight = 400.dp,
            minimumPreviewHeight = minimum
        )

        assertEquals(minimum, limit)
    }

    @Test
    fun `on a short screen the maximum never drops below the minimum`() {
        val limit = postScanPreviewHeightLimit(
            availableHeight = 300.dp,
            formHeight = 0.dp,
            minimumPreviewHeight = minimum
        )

        assertEquals(minimum, limit)
    }

    @Test
    fun `non-positive available height falls back to the minimum`() {
        val limit = postScanPreviewHeightLimit(
            availableHeight = 0.dp,
            formHeight = 200.dp,
            minimumPreviewHeight = minimum
        )

        assertEquals(minimum, limit)
    }

    @Test
    fun `a new window is laid out at once, even mid-gesture`() {
        assertEquals(
            PostScanPreviewResize.Snap,
            postScanPreviewResize(isNewWindow = true, isHeld = true, isReducedMotion = false)
        )
    }

    @Test
    fun `a held review keeps the preview where it is`() {
        assertEquals(
            PostScanPreviewResize.Defer,
            postScanPreviewResize(isNewWindow = false, isHeld = true, isReducedMotion = false)
        )
        assertEquals(
            PostScanPreviewResize.Defer,
            postScanPreviewResize(isNewWindow = false, isHeld = true, isReducedMotion = true)
        )
    }

    @Test
    fun `a free review animates unless animations are off`() {
        assertEquals(
            PostScanPreviewResize.Animate,
            postScanPreviewResize(isNewWindow = false, isHeld = false, isReducedMotion = false)
        )
        assertEquals(
            PostScanPreviewResize.Snap,
            postScanPreviewResize(isNewWindow = false, isHeld = false, isReducedMotion = true)
        )
    }
}
