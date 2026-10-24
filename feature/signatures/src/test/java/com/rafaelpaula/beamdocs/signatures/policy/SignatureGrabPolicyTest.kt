package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Where an element is drawn and where it answers, from the one geometry. The frame is
 * a phone page cell at density 1, so pixels read as dp: a 370 x 523 page with a 3:1
 * signature at its default size, about 86 x 29 dp, and a short "Te" text about
 * 25 x 10 dp, which the old knob over the image's corner hid.
 */
class SignatureGrabPolicyTest {

    private val frame = SignaturePageFrame(
        widthPx = 370f,
        heightPx = 523f,
        signatureAspectRatio = 3f
    )

    private val metrics = SignatureFrameMetrics(
        minTouchPx = MinTouch,
        framePaddingPx = Padding,
        knobRadiusPx = KnobRadius
    )

    private fun zones(
        x: Float = 0.3f,
        y: Float = 0.7f,
        widthPx: Float = 86f,
        pageFrame: SignaturePageFrame = frame,
        frameMetrics: SignatureFrameMetrics = metrics
    ) = SignatureGrabPolicy.zones(
        placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = x,
            yPercent = y,
            widthPercent = widthPx / pageFrame.widthPx
        ),
        frame = pageFrame,
        metrics = frameMetrics
    )

    @Test
    fun `every point of a small flat signature moves it, its corners too`() {
        val zones = zones()
        val s = zones.signature
        val midX = (s.left + s.right) / 2f
        val midY = (s.top + s.bottom) / 2f

        listOf(
            midX to midY,
            s.left to midY,
            s.right to midY,
            midX to s.top,
            midX to s.bottom,
            s.left to s.top,
            s.right to s.top,
            s.left to s.bottom,
            s.right to s.bottom
        ).forEach { (px, py) ->
            assertEquals("($px, $py)", SignatureGrab.Move, zones.grabAt(px, py))
        }
    }

    @Test
    fun `the knob sits beyond the corner and does not cover the image`() {
        val zones = zones()
        val s = zones.signature
        val knob = zones.knob

        assertTrue("knob right of the image", knob.centerX > s.right)
        assertTrue("knob below the image", knob.centerY > s.bottom)
        val toCorner = hypot(knob.centerX - s.right, knob.centerY - s.bottom)
        assertTrue("disc clear of the corner: $toCorner", toCorner > knob.radius)
        // The frame's own corner falls inside the disc, so the knob joins the frame.
        val toFrameCorner = hypot(
            knob.centerX - zones.selection.right,
            knob.centerY - zones.selection.bottom
        )
        assertTrue("frame corner in the disc: $toFrameCorner", toFrameCorner < knob.radius)
    }

    @Test
    fun `a short text is smaller than the knob and still not covered`() {
        val zones = zones(pageFrame = frame.copy(signatureAspectRatio = 2.5f), widthPx = 25f)
        val s = zones.signature

        assertTrue("taller than the text: ${s.height}", 2 * KnobRadius > s.height)
        assertFalse(zones.knob.contains(s.right, s.bottom))
        assertEquals(SignatureGrab.Move, zones.grabAt(s.right - 1f, s.bottom - 1f))
    }

    @Test
    fun `the frame is drawn the padding outside the image`() {
        val zones = zones()
        val s = zones.signature

        assertEquals(s.left - Padding, zones.selection.left, 0.01f)
        assertEquals(s.top - Padding, zones.selection.top, 0.01f)
        assertEquals(s.right + Padding, zones.selection.right, 0.01f)
        assertEquals(s.bottom + Padding, zones.selection.bottom, 0.01f)
    }

    @Test
    fun `the knob and the touch target around it resize`() {
        val zones = zones()
        val knob = zones.knob

        assertEquals(SignatureGrab.Resize, zones.grabAt(knob.centerX, knob.centerY))
        assertEquals(
            SignatureGrab.Resize,
            zones.grabAt(knob.centerX + MinTouch / 2f - 1f, knob.centerY + MinTouch / 2f - 1f)
        )
        assertEquals(MinTouch, zones.handle.width, 0.01f)
        assertEquals(MinTouch, zones.handle.height, 0.01f)
        assertEquals(knob.centerX + MinTouch / 2f, zones.touchBounds.right, 0.01f)
        assertEquals(knob.centerY + MinTouch / 2f, zones.touchBounds.bottom, 0.01f)
    }

    @Test
    fun `an element that is not selected answers only across its move area`() {
        val zones = zones()
        val s = zones.signature
        val knob = zones.knob

        assertEquals(zones.touchBounds, zones.hitBounds(selected = true))
        val idle = zones.hitBounds(selected = false)
        assertEquals(zones.moveBounds, idle)
        assertTrue(idle.contains((s.left + s.right) / 2f, (s.top + s.bottom) / 2f))
        assertFalse("no knob without a selection", idle.contains(knob.centerX, knob.centerY))
        assertFalse(idle.contains(s.right + Padding / 2f, (s.top + s.bottom) / 2f))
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
    fun `at the bottom-end page edge the knob moves inward and still resizes where it is drawn`() {
        val height = 86f / 3f
        val zones = zones(
            x = (frame.widthPx - 86f) / frame.widthPx,
            y = (frame.heightPx - height) / frame.heightPx
        )
        val s = zones.signature
        val knob = zones.knob

        assertEquals(frame.widthPx - KnobRadius, knob.centerX, 0.01f)
        assertEquals(frame.heightPx - KnobRadius, knob.centerY, 0.01f)
        assertEquals(frame.widthPx, zones.touchBounds.right, 0.01f)
        assertEquals(frame.heightPx, zones.touchBounds.bottom, 0.01f)
        assertEquals(frame.widthPx, zones.selection.right, 0.01f)
        assertEquals(frame.heightPx, zones.selection.bottom, 0.01f)
        assertEquals(SignatureGrab.Resize, zones.grabAt(knob.centerX, knob.centerY))
        // The knob now covers the image's corner, and there it resizes.
        assertEquals(SignatureGrab.Resize, zones.grabAt(s.right - 4f, s.bottom - 4f))
        assertEquals(SignatureGrab.Move, zones.grabAt(s.right - 2 * KnobRadius - 2f, s.bottom - 2f))
        assertEquals(SignatureGrab.Move, zones.grabAt(s.right - 2f, s.top + 2f))
    }

    @Test
    fun `at the top-start page edge the frame and the move area are cut to the page`() {
        val zones = zones(x = 0f, y = 0f)

        assertEquals(0f, zones.touchBounds.left, 0.01f)
        assertEquals(0f, zones.touchBounds.top, 0.01f)
        assertEquals(0f, zones.selection.left, 0.01f)
        assertEquals(0f, zones.selection.top, 0.01f)
        assertEquals(SignatureGrab.Move, zones.grabAt(1f, 1f))
    }

    @Test
    fun `a very flat signature keeps all of its image movable`() {
        val zones = zones(pageFrame = frame.copy(signatureAspectRatio = 10f))
        val s = zones.signature

        assertEquals(SignatureGrab.Move, zones.grabAt(s.right - 1f, s.bottom - 1f))
        assertEquals(SignatureGrab.Move, zones.grabAt(s.left + 1f, s.top + 1f))
        assertEquals(SignatureGrab.Resize, zones.grabAt(zones.knob.centerX, zones.knob.centerY))
    }

    @Test
    fun `a large signature is not grown, and its frame and handle reach outward`() {
        val zones = zones(x = 0.1f, y = 0.1f, widthPx = 200f)
        val s = zones.signature

        assertEquals(s.left - Padding, zones.touchBounds.left, 0.01f)
        assertEquals(s.top - Padding, zones.touchBounds.top, 0.01f)
        assertEquals(zones.knob.centerX + MinTouch / 2f, zones.touchBounds.right, 0.01f)
        assertEquals(SignatureGrab.Move, zones.grabAt(s.left - Padding / 2f, s.top))
        assertEquals(SignatureGrab.Move, zones.grabAt(s.left + 1f, s.bottom - 1f))
    }

    @Test
    fun `at three times zoom the same screen sizes come out a third as large on the page`() {
        val third = SignatureFrameMetrics(MinTouch / 3f, Padding / 3f, KnobRadius / 3f)
        val zones = zones(frameMetrics = third)
        val s = zones.signature

        assertEquals(KnobRadius / 3f, zones.knob.radius, 0.01f)
        assertEquals(MinTouch / 3f, zones.handle.width, 0.01f)
        assertEquals(s.right + Padding / 3f, zones.selection.right, 0.01f)
        assertTrue(hypot(zones.knob.centerX - s.right, zones.knob.centerY - s.bottom) > zones.knob.radius)
    }

    private companion object {
        const val MinTouch = 48f
        const val Padding = 4f
        const val KnobRadius = 9f
    }
}
