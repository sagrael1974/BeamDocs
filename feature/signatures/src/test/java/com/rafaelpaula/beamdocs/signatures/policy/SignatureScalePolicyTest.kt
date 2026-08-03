package com.rafaelpaula.beamdocs.signatures.policy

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

    private companion object {
        const val DELTA = 0.0001f
    }
}
