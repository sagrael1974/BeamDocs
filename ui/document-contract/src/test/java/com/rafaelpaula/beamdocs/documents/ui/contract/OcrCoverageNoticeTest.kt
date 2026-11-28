package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout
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

    /** Page tools R3c AC1: the labels are the displayed numbers of the revision shown. */
    @Test
    fun `an applied order labels failed and skipped pages with their displayed numbers`() {
        val coverage = coverageOf(OcrPageOutcome.OCR_FAILED, OcrPageOutcome.SKIPPED_BY_BUDGET, OcrPageOutcome.SKIPPED_BY_BUDGET)
        val order = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 0, 0)))

        val notice = requireNotNull(OcrCoverageNotice.from(coverage, CommittedPageLayout.Applied(order)))

        assertEquals("2", notice.failedPages.toPageRunLabel())
        assertEquals("1, 3", notice.skippedPages.toPageRunLabel())
    }

    @Test
    fun `a rotation-only revision keeps the source labels`() {
        val coverage = coverageOf(OcrPageOutcome.OCR_FAILED, OcrPageOutcome.OCR_TEXT, OcrPageOutcome.SKIPPED_BY_BUDGET)
        val rotated = requireNotNull(PageLayout.of(listOf(0, 1, 2), listOf(90, 0, 180)))

        assertEquals(
            OcrCoverageNotice.from(coverage, CommittedPageLayout.Source),
            OcrCoverageNotice.from(coverage, CommittedPageLayout.Applied(rotated))
        )
    }

    /** AC2: the explicit source order is the one-argument call. */
    @Test
    fun `an explicit source order gives the same labels as the one-argument call`() {
        val coverage = coverageOf(OcrPageOutcome.OCR_FAILED, OcrPageOutcome.OCR_TEXT, OcrPageOutcome.SKIPPED_BY_BUDGET)

        val notice = requireNotNull(OcrCoverageNotice.from(coverage, CommittedPageLayout.Source))

        assertEquals(OcrCoverageNotice.from(coverage), notice)
        assertEquals("1", notice.failedPages.toPageRunLabel())
        assertEquals("3", notice.skippedPages.toPageRunLabel())
    }

    /** AC3: coverage first, then the order; an unknown or short order gives the title only. */
    @Test
    fun `absent or complete coverage shows nothing for every layout state`() {
        val complete = coverageOf(OcrPageOutcome.NATIVE_TEXT, OcrPageOutcome.OCR_TEXT, OcrPageOutcome.OCR_NO_TEXT)
        listOf(CommittedPageLayout.Source, CommittedPageLayout.Applied(REVERSED_3), CommittedPageLayout.Unknown)
            .forEach { layout ->
                assertNull("$layout", OcrCoverageNotice.from(null, layout))
                assertNull("$layout", OcrCoverageNotice.from(complete, layout))
            }
    }

    @Test
    fun `an unknown order or an index the layout does not hold gives the title only`() {
        val coverage = coverageOf(OcrPageOutcome.OCR_FAILED, OcrPageOutcome.OCR_TEXT, OcrPageOutcome.SKIPPED_BY_BUDGET)
        val titleOnly = OcrCoverageNotice(failedPages = emptyList(), skippedPages = emptyList())
        val twoPages = requireNotNull(PageLayout.of(listOf(1, 0), listOf(0, 0)))

        assertEquals(titleOnly, OcrCoverageNotice.from(coverage, CommittedPageLayout.Unknown))
        assertEquals(titleOnly, OcrCoverageNotice.from(coverage, CommittedPageLayout.Applied(twoPages)))
    }

    /** Coverage of another page count than the layout: even in-range indices are not mapped. */
    @Test
    fun `coverage recorded for another page count gives the title only`() {
        val outcomes = List(40) { index -> if (index == 2) OcrPageOutcome.OCR_FAILED else OcrPageOutcome.OCR_TEXT }
        val reversed45 = requireNotNull(PageLayout.of((44 downTo 0).toList(), List(45) { 0 }))

        assertEquals(
            OcrCoverageNotice(failedPages = emptyList(), skippedPages = emptyList()),
            OcrCoverageNotice.from(coverageOf(*outcomes.toTypedArray()), CommittedPageLayout.Applied(reversed45))
        )
    }

    /** Variant B of R3C-15: old coverage is never labelled with a new layout. */
    @Test
    fun `a matching pair gives its own notice`() {
        val coverage = coverageOf(OcrPageOutcome.OCR_FAILED, OcrPageOutcome.OCR_TEXT, OcrPageOutcome.OCR_TEXT)

        val notice = chooseOcrCoverageNotice(JSON_A, coverage, JSON_A, CommittedPageLayout.Applied(REVERSED_3), LAST)

        assertEquals("3", notice?.failedPages?.toPageRunLabel())
    }

    @Test
    fun `a mismatch keeps the last matching notice and never pairs old coverage with the new layout`() {
        val coverage = coverageOf(OcrPageOutcome.OCR_FAILED, OcrPageOutcome.OCR_TEXT, OcrPageOutcome.OCR_TEXT)

        listOf(null, JSON_B).forEach { current ->
            listOf(CommittedPageLayout.Source, CommittedPageLayout.Applied(REVERSED_3), CommittedPageLayout.Unknown)
                .forEach { layout ->
                    assertEquals("$current $layout", LAST, chooseOcrCoverageNotice(JSON_A, coverage, current, layout, LAST))
                }
        }
    }

    @Test
    fun `no previous match gives no notice`() {
        val coverage = coverageOf(OcrPageOutcome.OCR_FAILED, OcrPageOutcome.OCR_TEXT, OcrPageOutcome.OCR_TEXT)

        assertNull(chooseOcrCoverageNotice(JSON_A, coverage, null, CommittedPageLayout.Source, null))
        assertNull(chooseOcrCoverageNotice(null, null, JSON_A, CommittedPageLayout.Source, null))
    }

    private companion object {
        const val JSON_A = "{\"layoutVersion\":2,\"synthetic\":\"a\"}"
        const val JSON_B = "{\"layoutVersion\":2,\"synthetic\":\"b\"}"
        val REVERSED_3 = requireNotNull(PageLayout.of(listOf(2, 1, 0), listOf(0, 0, 0)))
        val LAST = OcrCoverageNotice(failedPages = listOf(43..43), skippedPages = listOf(1..5))
    }

    private fun coverageOf(vararg outcomes: OcrPageOutcome): OcrExtractionCoverage =
        OcrExtractionCoverage(
            totalPages = outcomes.size,
            pages = outcomes.mapIndexed { index, outcome -> OcrPageCoverage(index, outcome) }
        )
}
