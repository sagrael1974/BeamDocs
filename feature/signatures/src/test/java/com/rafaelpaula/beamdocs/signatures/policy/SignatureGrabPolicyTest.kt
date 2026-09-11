package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Move or resize, decided where the finger comes down. The frame is a phone page
 * cell at density 1, so pixels read as dp: a 370 x 523 page with a 3:1 signature at
 * its default size, about 86 x 29 dp. That is the size at which the old four hidden
 * corner boxes covered the whole image and no drag could move it.
 */
class SignatureGrabPolicyTest {

    private val frame = SignaturePageFrame(
        widthPx = 370f,
        heightPx = 523f,
        signatureAspectRatio = 3f
    )

    private fun zones(
        x: Float = 0.3f,
        y: Float = 0.7f,
        widthPx: Float = 86f,
        pageFrame: SignaturePageFrame = frame
    ) = SignatureGrabPolicy.zones(
        placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = x,
            yPercent = y,
            widthPercent = widthPx / pageFrame.widthPx
        ),
        frame = pageFrame,
        minTouchPx = MinTouch,
        handleInsetPx = HandleInset
    )

    @Test
    fun `the centre and every edge of a small flat signature move it`() {
        val zones = zones()
        val s = zones.signature
        val midY = (s.top + s.bottom) / 2f

        listOf(
            (s.left + s.right) / 2f to midY,
            s.left to midY,
            s.right to s.top,
            s.right to midY,
            (s.left + s.right) / 2f to s.top,
            s.left to s.bottom,
            s.right - HandleInset - 1f to s.bottom
        ).forEach { (px, py) ->
            assertEquals("($px, $py)", SignatureGrab.Move, zones.grabAt(px, py))
        }
    }

    @Test
    fun `a signature shorter than the touch target gets a taller move area at its drawn size`() {
        val zones = zones()
        val s = zones.signature

        assertEquals(86f, s.width, 0.01f)
        assertEquals(86f / 3f, s.height, 0.01f)
        // The move area is grown evenly around the image to the minimum touch target.
        val grow = (MinTouch - s.height) / 2f
        assertEquals(s.top - grow, zones.touchBounds.top, 0.01f)
        assertEquals(SignatureGrab.Move, zones.grabAt(s.left + 10f, s.top - grow + 1f))
        assertFalse(zones.touchBounds.contains(s.left - 20f, (s.top + s.bottom) / 2f))
    }

    @Test
    fun `only the corner under the knob and the area outside it resize`() {
        val zones = zones()
        val s = zones.signature

        assertEquals(SignatureGrab.Resize, zones.grabAt(s.right - 2f, s.bottom - 2f))
        assertEquals(SignatureGrab.Resize, zones.grabAt(s.right + 30f, s.bottom + 30f))
        assertEquals(SignatureGrab.Move, zones.grabAt(s.right - HandleInset - 2f, s.bottom - 2f))
        // The handle reaches outward from the corner and the touch area includes it.
        assertEquals(s.right - HandleInset + MinTouch, zones.touchBounds.right, 0.01f)
        assertEquals(s.bottom - HandleInset + MinTouch, zones.touchBounds.bottom, 0.01f)
    }

    @Test
    fun `at the bottom-end page edge the image still moves and only the knob corner resizes`() {
        val height = 86f / 3f
        val zones = zones(
            x = (frame.widthPx - 86f) / frame.widthPx,
            y = (frame.heightPx - height) / frame.heightPx
        )
        val s = zones.signature

        assertEquals(frame.widthPx, zones.touchBounds.right, 0.01f)
        assertEquals(frame.heightPx, zones.touchBounds.bottom, 0.01f)
        assertEquals(HandleInset, zones.handle.width, 0.01f)
        assertEquals(HandleInset, zones.handle.height, 0.01f)
        assertEquals(SignatureGrab.Move, zones.grabAt(s.right - HandleInset - 2f, s.bottom - 2f))
        assertEquals(SignatureGrab.Move, zones.grabAt(s.right - 2f, s.top + 2f))
        assertEquals(SignatureGrab.Resize, zones.grabAt(s.right - 2f, s.bottom - 2f))
    }

    @Test
    fun `at the top-start page edge the move area is cut to the page`() {
        val zones = zones(x = 0f, y = 0f)

        assertEquals(0f, zones.touchBounds.left, 0.01f)
        assertEquals(0f, zones.touchBounds.top, 0.01f)
        assertEquals(SignatureGrab.Move, zones.grabAt(1f, 1f))
    }

    @Test
    fun `a very flat signature keeps almost all of its image movable`() {
        val flatFrame = frame.copy(signatureAspectRatio = 10f)
        val zones = zones(pageFrame = flatFrame)
        val s = zones.signature
        // 8.6 px tall: the inset is capped at half the height instead of the full 12.
        val inset = s.height / 2f

        assertEquals(s.right - inset, zones.handle.left, 0.01f)
        assertEquals(SignatureGrab.Move, zones.grabAt(s.right - inset - 1f, s.bottom - 1f))
        assertEquals(SignatureGrab.Resize, zones.grabAt(s.right - 1f, s.bottom - 1f))
    }

    @Test
    fun `a large signature is not grown and its handle still reaches outward`() {
        val zones = zones(x = 0.1f, y = 0.1f, widthPx = 200f)
        val s = zones.signature

        assertEquals(s.left, zones.touchBounds.left, 0.01f)
        assertEquals(s.top, zones.touchBounds.top, 0.01f)
        assertEquals(s.right - HandleInset + MinTouch, zones.touchBounds.right, 0.01f)
        assertEquals(SignatureGrab.Move, zones.grabAt(s.left + 1f, s.bottom - 1f))
    }

    private companion object {
        const val MinTouch = 48f
        const val HandleInset = 12f
    }
}
