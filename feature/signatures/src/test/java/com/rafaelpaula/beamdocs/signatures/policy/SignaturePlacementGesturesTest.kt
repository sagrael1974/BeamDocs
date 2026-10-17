package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Placement math shared by the standalone signing page and the in-place viewer
 * overlay. Both surfaces call this, so a regression here changes where the
 * signature lands in every signing entry point.
 */
class SignaturePlacementGesturesTest {

    // 1000 x 1000 page with a 2:1 signature keeps the arithmetic readable: a width
    // percent of 0.2 is 200px wide and 100px tall.
    private val frame = SignaturePageFrame(
        widthPx = 1000f,
        heightPx = 1000f,
        signatureAspectRatio = 2f
    )

    private fun placement(x: Float, y: Float, width: Float = 0.2f) = SignaturePlacement(
        pageIndex = 0,
        xPercent = x,
        yPercent = y,
        widthPercent = width
    )

    @Test
    fun `pan without zoom moves the signature by the drag distance`() {
        val result = SignaturePlacementGestures.transform(
            placement = placement(x = 0.1f, y = 0.1f),
            frame = frame,
            panX = 50f,
            panY = -30f,
            zoomChange = 1f
        )

        assertEquals(0.15f, result.xPercent, 0.0001f)
        assertEquals(0.07f, result.yPercent, 0.0001f)
        assertEquals(0.2f, result.widthPercent, 0.0001f)
    }

    @Test
    fun `pan is clamped to the page instead of leaving it`() {
        val result = SignaturePlacementGestures.transform(
            placement = placement(x = 0.1f, y = 0.1f),
            frame = frame,
            panX = -400f,
            panY = 5000f,
            zoomChange = 1f
        )

        assertEquals(0f, result.xPercent, 0.0001f)
        // 1000px page minus the 100px tall signature.
        assertEquals(0.9f, result.yPercent, 0.0001f)
    }

    @Test
    fun `zoom grows the signature around its own centre`() {
        val start = placement(x = 0.4f, y = 0.4f)

        val result = SignaturePlacementGestures.transform(
            placement = start,
            frame = frame,
            panX = 0f,
            panY = 0f,
            zoomChange = 1.5f
        )

        assertTrue(result.widthPercent > start.widthPercent)
        val grownWidth = frame.widthPx * result.widthPercent
        val oldWidth = frame.widthPx * start.widthPercent
        // Half of the extra width is taken off the left edge, so the centre holds.
        assertEquals(
            frame.widthPx * start.xPercent - (grownWidth - oldWidth) / 2f,
            frame.widthPx * result.xPercent,
            0.01f
        )
    }

    @Test
    fun `zoom cannot push the signature past the scale bounds`() {
        val result = SignaturePlacementGestures.transform(
            placement = placement(x = 0.1f, y = 0.1f, width = SignatureScalePolicy.MAX_WIDTH_PERCENT),
            frame = frame,
            panX = 0f,
            panY = 0f,
            zoomChange = 4f
        )

        assertEquals(SignatureScalePolicy.MAX_WIDTH_PERCENT, result.widthPercent, 0.0001f)
    }

    @Test
    fun `dragging the resize handle outward keeps the top-left pinned`() {
        val start = placement(x = 0.3f, y = 0.3f)

        val result = SignaturePlacementGestures.handleDrag(
            placement = start,
            frame = frame,
            dragX = 100f,
            dragY = 0f
        )

        assertEquals(0.3f, result.xPercent, 0.0001f)
        assertEquals(0.3f, result.yPercent, 0.0001f)
        assertEquals(0.3f, result.widthPercent, 0.0001f)
    }

    @Test
    fun `the handle drag follows whichever axis the finger moved further`() {
        val start = placement(x = 0.3f, y = 0.3f)

        // A mostly vertical drag: the vertical delta wins and is converted to a width
        // delta through the aspect ratio.
        val result = SignaturePlacementGestures.handleDrag(
            placement = start,
            frame = frame,
            dragX = 10f,
            dragY = 50f
        )

        assertEquals(0.3f, result.widthPercent, 0.0001f)
    }

    @Test
    fun `shrinking with the handle stops at the minimum width without moving the signature`() {
        val start = placement(x = 0.3f, y = 0.3f)

        val result = SignaturePlacementGestures.handleDrag(
            placement = start,
            frame = frame,
            dragX = -500f,
            dragY = 0f
        )

        assertEquals(SignatureScalePolicy.MIN_WIDTH_PERCENT, result.widthPercent, 0.0001f)
        assertEquals(0.3f, result.xPercent, 0.0001f)
        assertEquals(0.3f, result.yPercent, 0.0001f)
    }

    @Test
    fun `panning far outside the page clamps to its origin`() {
        val narrowFrame = frame.copy(widthPx = 100f, heightPx = 100f)

        val result = SignaturePlacementGestures.transform(
            placement = placement(x = 0.5f, y = 0.5f, width = SignatureScalePolicy.MAX_WIDTH_PERCENT),
            frame = narrowFrame,
            panX = -500f,
            panY = -500f,
            zoomChange = 1f
        )

        assertEquals(0f, result.xPercent, 0.0001f)
        assertEquals(0f, result.yPercent, 0.0001f)
    }

    @Test
    fun `a text frame pinches below the signature's minimum width`() {
        val textFrame = frame.copy(bounds = StampSizeBounds.Text)

        val result = SignaturePlacementGestures.transform(
            placement = placement(x = 0.1f, y = 0.1f, width = 0.1f),
            frame = textFrame,
            panX = 0f,
            panY = 0f,
            zoomChange = 0.5f
        )

        // The signature range would have pushed this back to 0.18; the text floor is the reducer's.
        assertEquals(0.05f, result.widthPercent, 0.0001f)
    }
}
