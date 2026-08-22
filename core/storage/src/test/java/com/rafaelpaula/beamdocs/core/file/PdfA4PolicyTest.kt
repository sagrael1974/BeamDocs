package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfA4PolicyTest {
    @Test
    fun `recognizes portrait A4 inside tolerance`() {
        val pageSize = PdfPageSize(widthPt = 596, heightPt = 840)

        assertTrue(PdfA4Policy.isPortraitA4(pageSize))
        assertTrue(PdfA4Policy.isA4Equivalent(pageSize))
        assertFalse(PdfA4Policy.isLandscapeA4Equivalent(pageSize))
    }

    @Test
    fun `recognizes landscape A4 equivalent but not portrait compliance`() {
        val pageSize = PdfPageSize(widthPt = 843, heightPt = 594)

        assertTrue(PdfA4Policy.isLandscapeA4Equivalent(pageSize))
        assertTrue(PdfA4Policy.isA4Equivalent(pageSize))
        assertFalse(PdfA4Policy.isPortraitA4(pageSize))
    }

    @Test
    fun `rejects non A4 pages outside tolerance`() {
        val pageSize = PdfPageSize(widthPt = 612, heightPt = 792)

        assertFalse(PdfA4Policy.isA4Equivalent(pageSize))
        assertEquals(50, PdfA4Policy.deviationFromA4(pageSize))
    }

    @Test
    fun `bounds A4 render size to memory cap`() {
        val renderSize = requireNotNull(
            PdfProcessingPolicy.calculateA4NormalizationRenderSize(
                pageWidthPt = PdfProcessingPolicy.A4_WIDTH_PT,
                pageHeightPt = PdfProcessingPolicy.A4_HEIGHT_PT
            )
        )
        val pixels = renderSize.width.toLong() * renderSize.height.toLong()
        val maxPixelsByBytes = PdfProcessingPolicy.A4_MAX_BYTES_PER_PAGE / 4L

        assertTrue(pixels <= maxPixelsByBytes)
        assertTrue(pixels <= (PdfProcessingPolicy.A4_MAX_MEGAPIXELS_PER_PAGE * 1_000_000).toLong())
        assertTrue(renderSize.width > 0)
        assertTrue(renderSize.height > 0)
    }

    @Test
    fun `A4 normalization uses compact document render target`() {
        val renderSize = requireNotNull(
            PdfProcessingPolicy.calculateA4NormalizationRenderSize(
                pageWidthPt = PdfProcessingPolicy.A4_WIDTH_PT,
                pageHeightPt = PdfProcessingPolicy.A4_HEIGHT_PT
            )
        )

        // Pins the 240 DPI compact A4 contract used for new scan PDFs.
        assertEquals(1_983, renderSize.width)
        assertEquals(2_807, renderSize.height)
    }
}
