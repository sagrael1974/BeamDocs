package com.rafaelpaula.beamdocs.signatures.domain.render

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import org.junit.Assert.assertEquals
import org.junit.Test

class SignaturePlacementPdfMappingTest {

    // A4 in points.
    private val a4w = 595f
    private val a4h = 842f

    private fun placement(x: Float, y: Float, w: Float) =
        SignaturePlacement(pageIndex = 0, xPercent = x, yPercent = y, widthPercent = w)

    @Test
    fun `width maps to a fraction of page width and height keeps aspect`() {
        // Square signature (1:1), 40% width on A4.
        val rect = SignatureOverlayGeometry.toPdfRect(
            placement = placement(0.1f, 0.1f, 0.4f),
            signatureWidthPx = 100, signatureHeightPx = 100,
            cropX = 0f, cropY = 0f, cropWidth = a4w, cropHeight = a4h
        )
        assertEquals(0.4f * a4w, rect.width, 0.01f)
        assertEquals(0.4f * a4w, rect.height, 0.01f) // 1:1 aspect
    }

    @Test
    fun `top-left percent flips to bottom-left points`() {
        // Signature placed at the very top (yPercent 0): its bottom sits at pageTop - height.
        val rect = SignatureOverlayGeometry.toPdfRect(
            placement = placement(0f, 0f, 0.5f),
            signatureWidthPx = 200, signatureHeightPx = 100, // 2:1 -> height = width/2
            cropX = 0f, cropY = 0f, cropWidth = a4w, cropHeight = a4h
        )
        val expectedWidth = 0.5f * a4w
        val expectedHeight = expectedWidth / 2f
        assertEquals(0f, rect.x, 0.01f)
        assertEquals(a4h - expectedHeight, rect.y, 0.01f)
    }

    @Test
    fun `placing at the bottom lands near y=0`() {
        // yPercent near the bottom: signature bottom approaches page bottom (y=0).
        val h = 100
        val w = 200
        val widthPercent = 0.5f
        val rect = SignatureOverlayGeometry.toPdfRect(
            placement = placement(0.25f, 1f, widthPercent),
            signatureWidthPx = w, signatureHeightPx = h,
            cropX = 0f, cropY = 0f, cropWidth = a4w, cropHeight = a4h
        )
        val heightPts = widthPercent * a4w * (h.toFloat() / w)
        // topFromTop = 1*H = a4h; bottom = a4h - a4h - heightPts = -heightPts
        assertEquals(-heightPts, rect.y, 0.01f)
        assertEquals(0.25f * a4w, rect.x, 0.01f)
    }

    @Test
    fun `landscape page maps against its own dimensions`() {
        val rect = SignatureOverlayGeometry.toPdfRect(
            placement = placement(0.2f, 0.2f, 0.3f),
            signatureWidthPx = 100, signatureHeightPx = 50,
            cropX = 0f, cropY = 0f, cropWidth = a4h, cropHeight = a4w // landscape: swapped
        )
        assertEquals(0.3f * a4h, rect.width, 0.01f)
        assertEquals(0.2f * a4h, rect.x, 0.01f)
    }

    @Test
    fun `non-zero crop box offsets the result`() {
        val cropX = 30f
        val cropY = 20f
        val cropW = 500f
        val cropH = 700f
        val rect = SignatureOverlayGeometry.toPdfRect(
            placement = placement(0.1f, 0.1f, 0.2f),
            signatureWidthPx = 100, signatureHeightPx = 100,
            cropX = cropX, cropY = cropY, cropWidth = cropW, cropHeight = cropH
        )
        val widthPts = 0.2f * cropW
        val heightPts = widthPts
        assertEquals(cropX + 0.1f * cropW, rect.x, 0.01f)
        assertEquals(cropY + (cropH - 0.1f * cropH - heightPts), rect.y, 0.01f)
    }

    @Test
    fun `A5 page keeps proportions`() {
        val a5w = 420f
        val a5h = 595f
        val rect = SignatureOverlayGeometry.toPdfRect(
            placement = placement(0.5f, 0.5f, 0.25f),
            signatureWidthPx = 300, signatureHeightPx = 150,
            cropX = 0f, cropY = 0f, cropWidth = a5w, cropHeight = a5h
        )
        val widthPts = 0.25f * a5w
        assertEquals(widthPts, rect.width, 0.01f)
        assertEquals(widthPts / 2f, rect.height, 0.01f)
        assertEquals(0.5f * a5w, rect.x, 0.01f)
    }

    // --- rotation ---

    @Test
    fun `normalize rotation snaps to quarter turns`() {
        assertEquals(0, SignatureOverlayGeometry.normalizeRotation(0))
        assertEquals(90, SignatureOverlayGeometry.normalizeRotation(90))
        assertEquals(270, SignatureOverlayGeometry.normalizeRotation(-90))
        assertEquals(90, SignatureOverlayGeometry.normalizeRotation(450))
        assertEquals(0, SignatureOverlayGeometry.normalizeRotation(45)) // non-multiple collapses
    }

    @Test
    fun `visible size swaps dimensions for quarter turns`() {
        assertEquals(200f to 300f, SignatureOverlayGeometry.visibleSize(0, 200f, 300f))
        assertEquals(300f to 200f, SignatureOverlayGeometry.visibleSize(90, 200f, 300f))
        assertEquals(200f to 300f, SignatureOverlayGeometry.visibleSize(180, 200f, 300f))
        assertEquals(300f to 200f, SignatureOverlayGeometry.visibleSize(270, 200f, 300f))
    }

    @Test
    fun `placement matrix maps the visible page exactly onto the crop box for every rotation`() {
        val cx = 10f
        val cy = 20f
        val cw = 200f
        val ch = 300f
        for (rotation in listOf(0, 90, 180, 270)) {
            val (visW, visH) = SignatureOverlayGeometry.visibleSize(rotation, cw, ch)
            val m = SignatureOverlayGeometry.pagePlacementMatrix(rotation, cx, cy, cw, ch)
            val corners = listOf(m.apply(0f, 0f), m.apply(visW, 0f), m.apply(visW, visH), m.apply(0f, visH))
            assertEquals("rotation $rotation minX", cx, corners.minOf { it.first }, 0.01f)
            assertEquals("rotation $rotation maxX", cx + cw, corners.maxOf { it.first }, 0.01f)
            assertEquals("rotation $rotation minY", cy, corners.minOf { it.second }, 0.01f)
            assertEquals("rotation $rotation maxY", cy + ch, corners.maxOf { it.second }, 0.01f)
        }
    }

    @Test
    fun `90-degree rotation sends the visible top-left corner to the page's lower-left`() {
        // Visible top-left in bottom-left coords is (0, visH); for R=90 it must land at the
        // crop box's lower-left. A wrong sign here is the classic rotated-flip bug.
        val cx = 10f
        val cy = 20f
        val cw = 200f
        val ch = 300f
        val (_, visH) = SignatureOverlayGeometry.visibleSize(90, cw, ch)
        val (px, py) = SignatureOverlayGeometry.pagePlacementMatrix(90, cx, cy, cw, ch).apply(0f, visH)
        assertEquals(cx, px, 0.01f)
        assertEquals(cy, py, 0.01f)
    }
}
