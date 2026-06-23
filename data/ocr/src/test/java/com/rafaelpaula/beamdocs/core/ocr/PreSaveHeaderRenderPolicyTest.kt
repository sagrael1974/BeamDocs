package com.rafaelpaula.beamdocs.core.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreSaveHeaderRenderPolicyTest {

    @Test
    fun `render policy keeps header roi and target width bounded`() {
        val spec = PreSaveHeaderRenderPolicy.calculate(pageWidth = 1_240, pageHeight = 1_754)

        assertEquals(960, spec.width)
        assertTrue(spec.height in 500..600)
        assertEquals(0, spec.sourceClip.left)
        assertEquals(0, spec.sourceClip.top)
        assertEquals(1_240, spec.sourceClip.right)
        assertTrue(spec.sourceClip.height in 690..710)
        assertTrue(spec.pixelCount <= PreSaveHeaderRenderPolicy.MAX_PIXELS)
    }

    @Test
    fun `render policy scales down extreme page sizes below max pixel budget`() {
        val spec = PreSaveHeaderRenderPolicy.calculate(pageWidth = 1_000, pageHeight = 20_000)

        assertTrue(spec.width <= PreSaveHeaderRenderPolicy.MAX_WIDTH)
        assertTrue(spec.pixelCount <= PreSaveHeaderRenderPolicy.MAX_PIXELS)
        assertEquals(0, spec.sourceClip.top)
        assertEquals(8_000, spec.sourceClip.bottom)
    }
}
