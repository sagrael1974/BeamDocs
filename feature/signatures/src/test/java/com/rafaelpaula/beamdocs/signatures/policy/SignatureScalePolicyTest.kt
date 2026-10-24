package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignatureScalePolicyTest {
    @Test
    fun `clamps width below minimum`() {
        assertEquals(
            SignatureScalePolicy.MIN_WIDTH_PERCENT,
            SignatureScalePolicy.clampWidth(0.08f),
            DELTA
        )
    }

    @Test
    fun `clamps width above maximum`() {
        assertEquals(
            SignatureScalePolicy.MAX_WIDTH_PERCENT,
            SignatureScalePolicy.clampWidth(0.9f),
            DELTA
        )
    }

    @Test
    fun `keeps width inside range unchanged`() {
        assertEquals(0.36f, SignatureScalePolicy.clampWidth(0.36f), DELTA)
    }

    @Test
    fun `scales width by gesture zoom`() {
        assertEquals(0.54f, SignatureScalePolicy.scaleWidth(0.36f, 1.5f), DELTA)
    }

    @Test
    fun `scaling cannot leave allowed range`() {
        assertEquals(
            SignatureScalePolicy.MAX_WIDTH_PERCENT,
            SignatureScalePolicy.scaleWidth(0.5f, 2f),
            DELTA
        )
        assertEquals(
            SignatureScalePolicy.MIN_WIDTH_PERCENT,
            SignatureScalePolicy.scaleWidth(0.2f, 0.5f),
            DELTA
        )
    }

    @Test
    fun `invalid input falls back to a valid minimum`() {
        assertEquals(
            SignatureScalePolicy.MIN_WIDTH_PERCENT,
            SignatureScalePolicy.clampWidth(Float.NaN),
            DELTA
        )
        assertEquals(
            0.32f,
            SignatureScalePolicy.scaleWidth(0.32f, Float.NaN),
            DELTA
        )
    }

    @Test
    fun `nudge moves placement by a small normalized step`() {
        val placement = SignaturePlacement(
            pageIndex = 2,
            xPercent = 0.4f,
            yPercent = 0.5f,
            widthPercent = 0.3f
        )

        val nudged = SignatureScalePolicy.nudgePlacement(
            placement = placement,
            direction = SignatureNudgeDirection.Left,
            signatureAspectRatio = 3f,
            pageAspectRatio = 0.7f
        )

        assertEquals(2, nudged.pageIndex)
        assertEquals(0.395f, nudged.xPercent, DELTA)
        assertEquals(0.5f, nudged.yPercent, DELTA)
        assertEquals(0.3f, nudged.widthPercent, DELTA)
    }

    @Test
    fun `nudge keeps placement inside page bounds`() {
        val placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = 0.99f,
            yPercent = 0.99f,
            widthPercent = 0.4f
        )

        val nudged = SignatureScalePolicy.nudgePlacement(
            placement = placement,
            direction = SignatureNudgeDirection.Down,
            signatureAspectRatio = 2f,
            pageAspectRatio = 0.5f
        )

        // Both axes stop a safe margin short of the edge, not flush against it.
        assertEquals(0.56f, nudged.xPercent, DELTA)
        assertEquals(0.86f, nudged.yPercent, DELTA)
    }

    @Test
    fun `nudge honours a custom step`() {
        val placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = 0.4f,
            yPercent = 0.5f,
            widthPercent = 0.3f
        )

        val moved = SignatureScalePolicy.nudgePlacement(
            placement = placement,
            direction = SignatureNudgeDirection.Right,
            signatureAspectRatio = 3f,
            pageAspectRatio = 0.7f,
            stepPercent = SignatureScalePolicy.MOVE_STEP_PERCENT
        )

        assertEquals(0.41f, moved.xPercent, DELTA)
    }

    @Test
    fun `one press scales the width by the factor and keeps the top-left corner`() {
        val placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = 0.2f,
            yPercent = 0.2f,
            widthPercent = 0.3f
        )

        val grown = resize(placement, ResizeFactor.Grow, signatureAspectRatio = 3f)
        assertEquals(0.33f, grown.widthPercent, DELTA)
        assertEquals(0.2f, grown.xPercent, DELTA)
        assertEquals(0.2f, grown.yPercent, DELTA)

        val shrunk = resize(placement, ResizeFactor.Shrink, signatureAspectRatio = 3f)
        assertEquals(0.3f / SignatureScalePolicy.RESIZE_FACTOR, shrunk.widthPercent, DELTA)
        assertEquals(0.2f, shrunk.xPercent, DELTA)
    }

    @Test
    fun `a short text and a long line take the same relative step`() {
        // The old step added 2 % of the page: half again for "Te", a few percent for a long line.
        val short = SignaturePlacement(pageIndex = 0, xPercent = 0.1f, yPercent = 0.1f, widthPercent = 0.04f)
        val long = SignaturePlacement(pageIndex = 0, xPercent = 0.1f, yPercent = 0.3f, widthPercent = 0.4f)

        val shortGrown = resize(short, ResizeFactor.Grow, signatureAspectRatio = 1.5f, bounds = StampSizeBounds.Text)
        val longGrown = resize(long, ResizeFactor.Grow, signatureAspectRatio = 20f, bounds = StampSizeBounds.Text)

        assertEquals(SignatureScalePolicy.RESIZE_FACTOR, shortGrown.widthPercent / short.widthPercent, DELTA)
        assertEquals(SignatureScalePolicy.RESIZE_FACTOR, longGrown.widthPercent / long.widthPercent, DELTA)
    }

    @Test
    fun `minus undoes plus away from the bounds`() {
        val start = SignaturePlacement(pageIndex = 0, xPercent = 0.2f, yPercent = 0.4f, widthPercent = 0.3f)

        var placement = start
        repeat(3) { placement = resize(placement, ResizeFactor.Grow, signatureAspectRatio = 3f) }
        repeat(3) { placement = resize(placement, ResizeFactor.Shrink, signatureAspectRatio = 3f) }

        assertEquals(start.widthPercent, placement.widthPercent, DELTA)
        assertEquals(start.xPercent, placement.xPercent, DELTA)
        assertEquals(start.yPercent, placement.yPercent, DELTA)
    }

    @Test
    fun `at the maximum width plus is out of reach and changes nothing`() {
        val placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = 0.1f,
            yPercent = 0.1f,
            widthPercent = SignatureScalePolicy.MAX_WIDTH_PERCENT
        )

        val grown = resize(placement, ResizeFactor.Grow, signatureAspectRatio = 3f)

        assertEquals(SignatureScalePolicy.MAX_WIDTH_PERCENT, grown.widthPercent, DELTA)
        assertEquals(ResizeReach(canGrow = false, canShrink = true), reach(placement, signatureAspectRatio = 3f))
    }

    @Test
    fun `a fresh check mark reaches the readability floor in five presses and then stops`() {
        // Default 1,8 % of the page high, floor 1,2 %: 1,8 / 1,1^4 is still above it.
        var placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = 0.3f,
            yPercent = 0.3f,
            widthPercent = SignatureScalePolicy.defaultWidthPercent(1f, A4_ASPECT_RATIO, StampSizeBounds.Text)
        )
        var presses = 0
        while (reach(placement, signatureAspectRatio = 1f, bounds = StampSizeBounds.Text).canShrink) {
            placement = resize(placement, ResizeFactor.Shrink, signatureAspectRatio = 1f, bounds = StampSizeBounds.Text)
            presses++
            assertTrue("never reached the floor", presses <= 10)
        }

        assertEquals(5, presses)
        assertEquals(StampSizeBounds.Text.minHeightPercent, heightOf(placement.widthPercent, 1f), DELTA)
        assertTrue(reach(placement, signatureAspectRatio = 1f, bounds = StampSizeBounds.Text).canGrow)
    }

    @Test
    fun `a width that is not a number resizes from the floor, never to NaN`() {
        val placement = SignaturePlacement(pageIndex = 0, xPercent = 0.2f, yPercent = 0.2f, widthPercent = Float.NaN)

        val grown = resize(placement, ResizeFactor.Grow, signatureAspectRatio = 3f)

        assertTrue(grown.widthPercent.isFinite())
        assertEquals(SignatureScalePolicy.MIN_WIDTH_PERCENT * SignatureScalePolicy.RESIZE_FACTOR, grown.widthPercent, DELTA)
        assertEquals(ResizeReach(canGrow = true, canShrink = false), reach(placement, signatureAspectRatio = 3f))
    }

    @Test
    fun `resize keeps an enlarged signature inside the page`() {
        // Anchored near the right/bottom edge: growing must pull it back in bounds.
        val placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = 0.7f,
            yPercent = 0.9f,
            widthPercent = 0.3f
        )

        val grown = SignatureScalePolicy.resizePlacement(
            placement = placement,
            factor = ResizeFactor.Grow,
            signatureAspectRatio = 2f,
            pageAspectRatio = 0.5f
        )

        val heightPercent = grown.widthPercent * 0.5f / 2f
        assert(grown.xPercent + grown.widthPercent <= 1f + DELTA)
        assert(grown.yPercent + heightPercent <= 1f + DELTA)
    }

    @Test
    fun `default size targets a signature-line height for realistic aspect ratios`() {
        // A4 portrait. A 4:1 and a 3:1 signature both land on the 5,5% target height.
        assertEquals(0.3111f, defaultWidth(signatureAspectRatio = 4f), DELTA)
        assertEquals(
            SignatureScalePolicy.TARGET_HEIGHT_PERCENT,
            heightOf(defaultWidth(signatureAspectRatio = 4f), signatureAspectRatio = 4f),
            DELTA
        )

        assertEquals(0.2333f, defaultWidth(signatureAspectRatio = 3f), DELTA)
        assertEquals(
            SignatureScalePolicy.TARGET_HEIGHT_PERCENT,
            heightOf(defaultWidth(signatureAspectRatio = 3f), signatureAspectRatio = 3f),
            DELTA
        )
    }

    @Test
    fun `tall ink stops at the width floor instead of taking half the page`() {
        // A square monogram and the QA scribble (aspect 0,52) both fall to the floor.
        // The scribble covered 49,8% of the page height at the old 0,36 width default.
        assertEquals(
            SignatureScalePolicy.MIN_WIDTH_PERCENT,
            defaultWidth(signatureAspectRatio = 1f),
            DELTA
        )
        assertEquals(0.1273f, heightOf(defaultWidth(1f), signatureAspectRatio = 1f), DELTA)

        assertEquals(
            SignatureScalePolicy.MIN_WIDTH_PERCENT,
            defaultWidth(signatureAspectRatio = 0.52f),
            DELTA
        )
        assertEquals(0.2448f, heightOf(defaultWidth(0.52f), signatureAspectRatio = 0.52f), DELTA)
    }

    @Test
    fun `height cap wins over the minimum width`() {
        // Aspect 0,25 is narrow enough that even MIN_WIDTH_PERCENT would cover 50%
        // of the page height, so the cap has to pull the width below the floor.
        val width = defaultWidth(signatureAspectRatio = 0.25f)

        assert(width < SignatureScalePolicy.MIN_WIDTH_PERCENT)
        assertEquals(
            SignatureScalePolicy.MAX_HEIGHT_PERCENT,
            heightOf(width, signatureAspectRatio = 0.25f),
            DELTA
        )
    }

    @Test
    fun `clamp keeps a safe margin from the page edges`() {
        val placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = 0f,
            yPercent = 0f,
            widthPercent = 0.3f
        )

        val clamped = SignatureScalePolicy.clampPlacement(
            placement = placement,
            signatureAspectRatio = 3f,
            pageAspectRatio = A4_ASPECT_RATIO
        )

        assertEquals(SignatureScalePolicy.SAFE_MARGIN_PERCENT, clamped.xPercent, DELTA)
        assertEquals(SignatureScalePolicy.SAFE_MARGIN_PERCENT, clamped.yPercent, DELTA)
    }

    @Test
    fun `clamp survives a signature too large for the margins`() {
        // The margins must shrink rather than produce an empty range to coerce into.
        val placement = SignaturePlacement(
            pageIndex = 0,
            xPercent = 0.9f,
            yPercent = 0.9f,
            widthPercent = 5f
        )

        val clamped = SignatureScalePolicy.clampPlacement(
            placement = placement,
            signatureAspectRatio = 0.05f,
            pageAspectRatio = A4_ASPECT_RATIO
        )

        val heightPercent = heightOf(clamped.widthPercent, signatureAspectRatio = 0.05f)
        assert(clamped.xPercent >= 0f)
        assert(clamped.yPercent >= 0f)
        assert(clamped.xPercent + clamped.widthPercent <= 1f + DELTA)
        assert(clamped.yPercent + heightPercent <= 1f + DELTA)
    }

    private fun resize(
        placement: SignaturePlacement,
        factor: ResizeFactor,
        signatureAspectRatio: Float,
        bounds: StampSizeBounds = StampSizeBounds.Signature
    ): SignaturePlacement = SignatureScalePolicy.resizePlacement(
        placement = placement,
        factor = factor,
        signatureAspectRatio = signatureAspectRatio,
        pageAspectRatio = A4_ASPECT_RATIO,
        bounds = bounds
    )

    private fun reach(
        placement: SignaturePlacement,
        signatureAspectRatio: Float,
        bounds: StampSizeBounds = StampSizeBounds.Signature
    ): ResizeReach = SignatureScalePolicy.resizeReach(
        placement = placement,
        signatureAspectRatio = signatureAspectRatio,
        pageAspectRatio = A4_ASPECT_RATIO,
        bounds = bounds
    )

    private fun defaultWidth(signatureAspectRatio: Float): Float =
        SignatureScalePolicy.defaultWidthPercent(
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = A4_ASPECT_RATIO
        )

    private fun heightOf(widthPercent: Float, signatureAspectRatio: Float): Float =
        widthPercent * A4_ASPECT_RATIO / signatureAspectRatio

    private companion object {
        const val DELTA = 0.0001f
        const val A4_ASPECT_RATIO = 0.7071f
    }
}
