package com.rafaelpaula.beamdocs.core.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrRenderPolicyTest {

    @Test
    fun `upscales low resolution pages for OCR readability`() {
        val size = OcrRenderPolicy.calculateBitmapSize(pageWidth = 600, pageHeight = 800)

        assertEquals(1_350, size.width)
        assertEquals(1_800, size.height)
    }

    @Test
    fun `uses higher target edge for normal document pages`() {
        val size = OcrRenderPolicy.calculateBitmapSize(pageWidth = 1_240, pageHeight = 1_754)

        assertEquals(1_555, size.width)
        assertEquals(2_200, size.height)
    }

    @Test
    fun `caps rendered bitmap pixels to avoid OCR memory spikes`() {
        val size = OcrRenderPolicy.calculateBitmapSize(pageWidth = 1, pageHeight = 10_000)
        val pixels = size.width.toLong() * size.height.toLong()

        assertTrue("Rendered OCR bitmap should stay inside memory cap", pixels <= OcrRenderPolicy.MAX_OCR_PIXELS)
        assertTrue("Very narrow pages should still render at least one pixel wide", size.width >= 1)
    }
}
