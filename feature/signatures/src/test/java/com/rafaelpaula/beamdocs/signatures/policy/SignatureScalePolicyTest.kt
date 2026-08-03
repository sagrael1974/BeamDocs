package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import org.junit.Assert.assertEquals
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

        assertEquals(0.6f, nudged.xPercent, DELTA)
        assertEquals(0.9f, nudged.yPercent, DELTA)
    }

    private companion object {
        const val DELTA = 0.0001f
    }
}
