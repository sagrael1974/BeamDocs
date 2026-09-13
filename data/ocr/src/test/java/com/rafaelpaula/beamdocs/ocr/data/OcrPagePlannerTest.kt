package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.core.ocr.OcrPagePlanner
import com.rafaelpaula.beamdocs.core.ocr.OcrPageRoute
import com.rafaelpaula.beamdocs.core.ocr.OcrPlannedPage
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriagePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

/** The bitmap OCR page budget over page-text lists (design plan §3, Slice 16c). */
class OcrPagePlannerTest {

    @Test
    fun `forty accepted native pages use no bitmap OCR`() {
        val plan = planFor(List(40) { nativePage(it) })

        assertEquals((0 until 40).toList(), plan.pagesOn(OcrPageRoute.NATIVE_TEXT))
        assertEquals(emptyList<Int>(), plan.pagesOn(OcrPageRoute.BITMAP_OCR))
    }

    @Test
    fun `an 80-page document with a rejected page at index 59 keeps 79 native pages and OCRs that page`() {
        val plan = planFor(List(80) { if (it == 59) "" else nativePage(it) })

        assertEquals(79, plan.pagesOn(OcrPageRoute.NATIVE_TEXT).size)
        assertEquals(listOf(59), plan.pagesOn(OcrPageRoute.BITMAP_OCR))
        assertEquals(emptyList<Int>(), plan.pagesOn(OcrPageRoute.SKIPPED_BY_BUDGET))
    }

    @Test
    fun `an 80-page scan OCRs its first 40 pages and skips the other 40`() {
        val plan = OcrPagePlanner.plan(
            report = OcrSourceTriagePolicy.nativeUnavailable(pageCount = 80),
            pageCount = 80,
            bitmapOcrBudget = Budget
        )

        assertEquals((0 until 40).toList(), plan.pagesOn(OcrPageRoute.BITMAP_OCR))
        assertEquals((40 until 80).toList(), plan.pagesOn(OcrPageRoute.SKIPPED_BY_BUDGET))
    }

    @Test
    fun `native pages do not use the budget`() {
        // Even pages carry text, odd pages are empty: 50 native pages and 50 pages needing OCR.
        val plan = planFor(List(100) { if (it % 2 == 0) nativePage(it) else "" })

        assertEquals(50, plan.pagesOn(OcrPageRoute.NATIVE_TEXT).size)
        assertEquals((1..79 step 2).toList(), plan.pagesOn(OcrPageRoute.BITMAP_OCR))
        assertEquals((81..99 step 2).toList(), plan.pagesOn(OcrPageRoute.SKIPPED_BY_BUDGET))
    }

    @Test
    fun `a page needing OCR after the budget is spent is skipped while later native pages stay native`() {
        val plan = planFor(List(60) { if (it <= 40) "" else nativePage(it) })

        assertEquals((0 until 40).toList(), plan.pagesOn(OcrPageRoute.BITMAP_OCR))
        assertEquals(listOf(40), plan.pagesOn(OcrPageRoute.SKIPPED_BY_BUDGET))
        assertEquals((41 until 60).toList(), plan.pagesOn(OcrPageRoute.NATIVE_TEXT))
    }

    @Test
    fun `a blank first page before 40 native pages is the only page recognized`() {
        val plan = planFor(listOf("") + (1..40).map { nativePage(it) })

        assertEquals(listOf(0), plan.pagesOn(OcrPageRoute.BITMAP_OCR))
        assertEquals((1..40).toList(), plan.pagesOn(OcrPageRoute.NATIVE_TEXT))
    }

    @Test
    fun `failed native extraction takes the same bounded bitmap path as an unavailable one`() {
        val plan = OcrPagePlanner.plan(
            report = OcrSourceTriagePolicy.nativeExtractionFailed(pageCount = 41),
            pageCount = 41,
            bitmapOcrBudget = Budget
        )

        assertEquals((0 until 40).toList(), plan.pagesOn(OcrPageRoute.BITMAP_OCR))
        assertEquals(listOf(40), plan.pagesOn(OcrPageRoute.SKIPPED_BY_BUDGET))
    }

    @Test
    fun `the plan lists every page once in document order`() {
        val plan = planFor(listOf(nativePage(0), "", nativePage(2)))

        assertEquals(listOf(0, 1, 2), plan.map { it.pageIndex })
    }

    @Test
    fun `a suspect encoding page claims a budget slot and is marked for candidate validation`() {
        val suspect = "Postfach 80000 M¸nchen, Gl‰ubiger-Nummer 0000, Vorst‰nde der Beispiel AG."
        val plan = planFor(listOf(nativePage(0), suspect, ""))

        assertEquals(listOf(1, 2), plan.pagesOn(OcrPageRoute.BITMAP_OCR))
        assertEquals(listOf(1), plan.filter { it.replacesEncodingSuspectText }.map { it.pageIndex })
    }

    private fun planFor(pageTexts: List<String>): List<OcrPlannedPage> =
        OcrPagePlanner.plan(
            report = OcrSourceTriagePolicy.evaluateNativeText(pageTexts),
            pageCount = pageTexts.size,
            bitmapOcrBudget = Budget
        )

    private fun List<OcrPlannedPage>.pagesOn(route: OcrPageRoute): List<Int> =
        filter { it.route == route }.map { it.pageIndex }

    private fun nativePage(index: Int): String =
        "Seite ${index + 1} Rechnung Kundennummer Zahlungsziel Betrag Bankverbindung"

    private companion object {
        val Budget = PdfProcessingPolicy.MAX_OCR_PAGES
    }
}
