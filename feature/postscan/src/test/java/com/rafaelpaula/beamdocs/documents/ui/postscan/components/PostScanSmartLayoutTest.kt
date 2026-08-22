package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class PostScanSmartLayoutTest {

    private val minimum = 252.dp

    @Test
    fun `preview takes the configured share on a mid screen`() {
        val height = postScanPreviewHeight(
            availableContentHeight = 500.dp,
            minimumPreviewHeight = minimum
        )

        assertEquals(500.dp * POST_SCAN_PREVIEW_HEIGHT_FRACTION, height)
    }

    @Test
    fun `preview keeps growing on a tall screen instead of hitting a cap`() {
        val height = postScanPreviewHeight(
            availableContentHeight = 900.dp,
            minimumPreviewHeight = minimum
        )

        assertEquals(900.dp * POST_SCAN_PREVIEW_HEIGHT_FRACTION, height)
    }

    @Test
    fun `preview never drops below the minimum on a short screen`() {
        val height = postScanPreviewHeight(
            availableContentHeight = 300.dp,
            minimumPreviewHeight = minimum
        )

        assertEquals(minimum, height)
    }

    @Test
    fun `non-positive available height falls back to the minimum`() {
        val height = postScanPreviewHeight(
            availableContentHeight = 0.dp,
            minimumPreviewHeight = minimum
        )

        assertEquals(minimum, height)
    }
}
