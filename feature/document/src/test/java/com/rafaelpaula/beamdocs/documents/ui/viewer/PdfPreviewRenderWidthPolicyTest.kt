package com.rafaelpaula.beamdocs.documents.ui.viewer

import com.rafaelpaula.beamdocs.core.file.PdfPreviewRenderWidthPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class PdfPreviewRenderWidthPolicyTest {

    @Test
    fun `portrait phone is width-limited and bucketed up to 100px`() {
        // FitHeight width = min(1080, 2400*0.707=1696) = 1080 -> bucket 1100.
        assertEquals(
            1100,
            PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(
                screenWidthPx = 1080,
                screenHeightPx = 2400,
                density = 2.75f
            )
        )
    }

    @Test
    fun `tablet portrait buckets to its own width`() {
        // min(1600, 2560*0.707=1809) = 1600 -> bucket 1600.
        assertEquals(
            1600,
            PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(
                screenWidthPx = 1600,
                screenHeightPx = 2560,
                density = 2.0f
            )
        )
    }

    @Test
    fun `narrow screen is clamped to the minimum render width`() {
        // min(480, 800*0.707=565) = 480, below MIN_RENDER_WIDTH_PX -> 600.
        assertEquals(
            PdfPreviewRenderWidthPolicy.MIN_RENDER_WIDTH_PX,
            PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(
                screenWidthPx = 480,
                screenHeightPx = 800,
                density = 1.5f
            )
        )
    }

    @Test
    fun `short wide area is height-limited by the A4 ratio`() {
        // Landscape / split-screen: min(2000, 900*0.707=636) = 636 -> bucket 700.
        // This is the FitHeight branch picking the height, not the width.
        assertEquals(
            700,
            PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(
                screenWidthPx = 2000,
                screenHeightPx = 900,
                density = 2.0f
            )
        )
    }

    @Test
    fun `density does not affect the predicted width`() {
        val low = PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(1080, 2400, 1.0f)
        val high = PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(1080, 2400, 4.0f)
        assertEquals(low, high)
    }

    @Test
    fun `bucketWidthPx rounds up to the next hundred and enforces the floor`() {
        assertEquals(600, PdfPreviewRenderWidthPolicy.bucketWidthPx(1))
        assertEquals(600, PdfPreviewRenderWidthPolicy.bucketWidthPx(600))
        assertEquals(700, PdfPreviewRenderWidthPolicy.bucketWidthPx(601))
        assertEquals(1100, PdfPreviewRenderWidthPolicy.bucketWidthPx(1080))
        assertEquals(1100, PdfPreviewRenderWidthPolicy.bucketWidthPx(1100))
    }

    @Test
    fun `fitHeightWidthPx picks the smaller of width and height times ratio`() {
        assertEquals(1080, PdfPreviewRenderWidthPolicy.fitHeightWidthPx(1080, 2400))
        assertEquals(636, PdfPreviewRenderWidthPolicy.fitHeightWidthPx(2000, 900))
    }
}
