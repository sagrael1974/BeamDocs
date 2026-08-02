package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfProcessingPolicyTest {

    @Test
    fun `accepts only positive page counts inside processing limit`() {
        assertFalse(PdfProcessingPolicy.isWithinPageLimit(0))
        assertTrue(PdfProcessingPolicy.isWithinPageLimit(PdfProcessingPolicy.MAX_PDF_PAGES))
        assertFalse(PdfProcessingPolicy.isWithinPageLimit(PdfProcessingPolicy.MAX_PDF_PAGES + 1))
    }

    @Test
    fun `keeps OCR and signing limits below accepted document limit`() {
        assertTrue(PdfProcessingPolicy.MAX_PDF_PAGES > PdfProcessingPolicy.MAX_OCR_PAGES)
        assertTrue(PdfProcessingPolicy.MAX_PDF_PAGES > PdfProcessingPolicy.MAX_SIGNING_PAGES)
        assertTrue(PdfProcessingPolicy.isWithinOcrPageLimit(PdfProcessingPolicy.MAX_OCR_PAGES))
        assertFalse(PdfProcessingPolicy.isWithinOcrPageLimit(PdfProcessingPolicy.MAX_OCR_PAGES + 1))
        assertTrue(PdfProcessingPolicy.isWithinSigningPageLimit(PdfProcessingPolicy.MAX_SIGNING_PAGES))
        assertFalse(PdfProcessingPolicy.isWithinSigningPageLimit(PdfProcessingPolicy.MAX_SIGNING_PAGES + 1))
    }

    @Test
    fun `accepts files up to configured size limit`() {
        assertTrue(PdfProcessingPolicy.isWithinFileSizeLimit(PdfProcessingPolicy.MAX_PDF_FILE_BYTES))
        assertFalse(PdfProcessingPolicy.isWithinFileSizeLimit(PdfProcessingPolicy.MAX_PDF_FILE_BYTES + 1))
    }

    @Test
    fun `keeps signing render bitmap inside memory budget`() {
        val size = PdfProcessingPolicy.calculateBoundedBitmapSize(
            pageWidth = 1,
            pageHeight = 20_000,
            targetWidth = PdfProcessingPolicy.SIGNING_RENDER_MAX_WIDTH,
            maxPixels = PdfProcessingPolicy.MAX_SIGNING_RENDER_PIXELS
        )
        val pixels = size.width.toLong() * size.height.toLong()

        assertTrue("Signing render should stay inside memory cap", pixels <= PdfProcessingPolicy.MAX_SIGNING_RENDER_PIXELS)
        assertTrue(size.width >= 1)
        assertTrue(size.height >= 1)
    }

    @Test
    fun `preserves requested render size when it fits memory budget`() {
        val size = PdfProcessingPolicy.calculateBoundedBitmapSize(
            pageWidth = 1_000,
            pageHeight = 1_500,
            targetWidth = 800,
            maxPixels = PdfProcessingPolicy.MAX_SIGNING_RENDER_PIXELS
        )

        assertEquals(800, size.width)
        assertEquals(1_200, size.height)
    }
}
