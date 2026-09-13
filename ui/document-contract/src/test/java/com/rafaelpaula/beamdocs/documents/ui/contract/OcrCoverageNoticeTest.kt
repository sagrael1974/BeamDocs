package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrCoverageNoticeTest {

    @Test
    fun `unknown coverage shows no notice`() {
        assertNull(OcrCoverageNotice.from(null))
    }

    @Test
    fun `complete coverage shows no notice even when a page was recognized as empty`() {
        val coverage = coverageOf(OcrPageOutcome.NATIVE_TEXT, OcrPageOutcome.OCR_NO_TEXT, OcrPageOutcome.OCR_TEXT)

        assertNull(OcrCoverageNotice.from(coverage))
    }

    @Test
    fun `failed and skipped pages are listed as one-based page runs`() {
        val outcomes = List(80) { index ->
            when {
                index == 2 || index in 6..8 -> OcrPageOutcome.OCR_FAILED
                index >= 40 -> OcrPageOutcome.SKIPPED_BY_BUDGET
                else -> OcrPageOutcome.OCR_TEXT
            }
        }

        val notice = requireNotNull(OcrCoverageNotice.from(coverageOf(*outcomes.toTypedArray())))

        assertEquals(listOf(3..3, 7..9), notice.failedPages)
        assertEquals(listOf(41..80), notice.skippedPages)
        assertEquals("3, 7–9", notice.failedPages.toPageRunLabel())
        assertEquals("41–80", notice.skippedPages.toPageRunLabel())
    }

    @Test
    fun `skipped pages alone leave the failed list empty`() {
        val notice = requireNotNull(
            OcrCoverageNotice.from(coverageOf(OcrPageOutcome.NATIVE_TEXT, OcrPageOutcome.SKIPPED_BY_BUDGET))
        )

        assertEquals(emptyList<IntRange>(), notice.failedPages)
        assertEquals("2", notice.skippedPages.toPageRunLabel())
    }

    private fun coverageOf(vararg outcomes: OcrPageOutcome): OcrExtractionCoverage =
        OcrExtractionCoverage(
            totalPages = outcomes.size,
            pages = outcomes.mapIndexed { index, outcome -> OcrPageCoverage(index, outcome) }
        )
}
