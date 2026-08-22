package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityBand
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityReason
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityScorer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrQualityScorerTest {

    @Test
    fun `scores meaningful structured OCR page as high quality`() {
        val page = OcrQualityScorer.scorePage(
            pageIndex = 0,
            source = OcrExtractionSource.OCR,
            text = """
                Invoice FV/123/2026
                Seller ACME Energy GmbH
                Invoice date 14.05.2026
                Total due 123,45 EUR
            """.trimIndent(),
            blockCount = 2,
            lineCount = 4,
            usedPreprocessFallback = false
        )

        assertEquals(OcrQualityBand.HIGH, page.band)
        assertEquals(OcrQualityReason.OK, page.reason)
    }

    @Test
    fun `scores tiny OCR output as low quality so fallback can run`() {
        val page = OcrQualityScorer.scorePage(
            pageIndex = 0,
            source = OcrExtractionSource.OCR,
            text = "Inv",
            blockCount = 1,
            lineCount = 1,
            usedPreprocessFallback = false
        )

        assertEquals(OcrQualityBand.LOW, page.band)
        assertEquals(OcrQualityReason.TOO_LITTLE_TEXT, page.reason)
    }

    @Test
    fun `summary counts low quality and preprocess fallback pages`() {
        val low = OcrQualityScorer.scorePage(
            pageIndex = 0,
            source = OcrExtractionSource.OCR,
            text = "",
            blockCount = 0,
            lineCount = 0,
            usedPreprocessFallback = true
        )
        val high = OcrQualityScorer.scorePage(
            pageIndex = 1,
            source = OcrExtractionSource.NATIVE_PDF_TEXT,
            text = "Bank statement with enough meaningful digital text and account details for OCR quality scoring.",
            blockCount = 3,
            lineCount = 6,
            usedPreprocessFallback = false
        )

        val summary = OcrQualityScorer.summarize(listOf(low, high))
        val json = OcrQualityScorer.encode(summary)

        assertEquals(1, summary.lowQualityPageCount)
        assertEquals(1, summary.preprocessFallbackPageCount)
        assertTrue(json.contains("\"preprocessFallbackPageCount\":1"))
        assertTrue(json.contains("\"reason\":\"TOO_LITTLE_TEXT\""))
    }
}
