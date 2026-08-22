package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.OcrQualityBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun `high resolution retry uses larger long edge when cap allows`() {
        val baseline = OcrRenderPolicy.calculateBitmapSize(
            pageWidth = 500,
            pageHeight = 1_000,
            mode = OcrRenderMode.BASELINE
        )
        val highRes = OcrRenderPolicy.calculateBitmapSize(
            pageWidth = 500,
            pageHeight = 1_000,
            mode = OcrRenderMode.HIGH_RES_RETRY
        )

        assertEquals(2_200, baseline.longEdge)
        assertEquals(3_000, highRes.longEdge)
        assertTrue(highRes.pixelCount > baseline.pixelCount)
    }

    @Test
    fun `high resolution retry respects OCR pixel cap`() {
        val highRes = OcrRenderPolicy.calculateBitmapSize(
            pageWidth = 10_000,
            pageHeight = 10_000,
            mode = OcrRenderMode.HIGH_RES_RETRY
        )

        assertTrue(highRes.pixelCount <= OcrRenderPolicy.MAX_OCR_PIXELS)
    }

    @Test
    fun `render size never returns zero dimensions`() {
        val baseline = OcrRenderPolicy.calculateBitmapSize(
            pageWidth = 0,
            pageHeight = 0,
            mode = OcrRenderMode.BASELINE
        )
        val highRes = OcrRenderPolicy.calculateBitmapSize(
            pageWidth = 0,
            pageHeight = 0,
            mode = OcrRenderMode.HIGH_RES_RETRY
        )

        assertTrue(baseline.width >= 1)
        assertTrue(baseline.height >= 1)
        assertTrue(highRes.width >= 1)
        assertTrue(highRes.height >= 1)
    }

    @Test
    fun `meaningful increase compares capped render sizes`() {
        val retryPolicy = OcrRetryPolicy()
        val baseline = OcrRenderPolicy.calculateBitmapSize(
            pageWidth = 10_000,
            pageHeight = 10_000,
            mode = OcrRenderMode.BASELINE
        )
        val highRes = OcrRenderPolicy.calculateBitmapSize(
            pageWidth = 10_000,
            pageHeight = 10_000,
            mode = OcrRenderMode.HIGH_RES_RETRY
        )

        assertTrue(baseline.pixelCount <= OcrRenderPolicy.MAX_OCR_PIXELS)
        assertTrue(highRes.pixelCount <= OcrRenderPolicy.MAX_OCR_PIXELS)
        assertFalse(retryPolicy.isMeaningfullyLarger(baseline = baseline, highRes = highRes))
    }

    @Test
    fun `retry is skipped when capped high resolution is not meaningfully larger`() {
        val retryPolicy = OcrRetryPolicy()
        val baseline = OcrRenderPolicy.BitmapSize(width = 2_200, height = 2_200)
        val highRes = OcrRenderPolicy.BitmapSize(width = 2_236, height = 2_236)

        assertFalse(retryPolicy.isMeaningfullyLarger(baseline = baseline, highRes = highRes))
    }

    @Test
    fun `retry result wins only with higher quality score`() {
        val retryPolicy = OcrRetryPolicy()

        assertTrue(retryPolicy.shouldUseRetryResult(baselineScore = 30, retryScore = 31))
        assertFalse(retryPolicy.shouldUseRetryResult(baselineScore = 30, retryScore = 30))
        assertFalse(retryPolicy.shouldUseRetryResult(baselineScore = 30, retryScore = 29))
    }

    @Test
    fun `retry only runs for configured low quality band`() {
        val retryPolicy = OcrRetryPolicy()

        assertTrue(retryPolicy.shouldRetryForBand(OcrQualityBand.LOW))
        assertFalse(retryPolicy.shouldRetryForBand(OcrQualityBand.MEDIUM))
        assertFalse(retryPolicy.shouldRetryForBand(OcrQualityBand.HIGH))
    }
}
