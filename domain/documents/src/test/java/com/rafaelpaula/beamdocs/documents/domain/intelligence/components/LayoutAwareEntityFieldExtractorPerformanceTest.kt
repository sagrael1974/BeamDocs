package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 4a performance gate.
 *
 * The extractor receives canonical OCR text rather than a PDF. This gate therefore checks the
 * boundary it owns: a 45-page and 60-page canonical layout with the same shape as the QA
 * documents. PDF render/OCR timing belongs to the Android OCR integration gate.
 *
 * Baseline is the same layout at three pages, which is exactly the page budget of
 * [LayoutAwareEntityFieldExtractor]. The page and line budgets are what make the extractor
 * independent of document length, so the gate counts the OCR lines the extractor reads: a long
 * document must read exactly as many as the baseline. The field extractors only see the bounded
 * lines, so this count is the whole length-dependent cost.
 *
 * Supersedes the earlier median-duration ratio: two microsecond medians taken on a shared CI
 * runner failed a run whose code had not changed (2026-09-17), and a count cannot.
 */
class LayoutAwareEntityFieldExtractorPerformanceTest {

    private val extractor = LayoutAwareEntityFieldExtractor()

    @Test
    fun `long repeated layout documents read no more OCR lines than the page budget`() {
        val baseline = repeatedInvoiceLayout(pageCount = BASELINE_PAGES)
        val fortyFivePages = repeatedInvoiceLayout(pageCount = 45)
        val sixtyPages = repeatedInvoiceLayout(pageCount = 60)

        // Every input carries the same first three pages, so bounded extraction must agree.
        val expected = extractor.extract(baseline)
        assertEquals(expected, extractor.extract(fortyFivePages))
        assertEquals(expected, extractor.extract(sixtyPages))

        val baselineReads = linesReadBy(baseline)
        assertTrue(
            "The 3-page baseline read $baselineReads lines, over the ${MAX_BUDGET_READS}-line budget",
            baselineReads <= MAX_BUDGET_READS
        )
        assertEquals("45 pages read more OCR lines than 3", baselineReads, linesReadBy(fortyFivePages))
        assertEquals("60 pages read more OCR lines than 3", baselineReads, linesReadBy(sixtyPages))
    }

    /**
     * Extracts once from a copy whose line list counts every element the extractor reads.
     * Building the copy maps every line into `rawLines` and `normalizedLines`; the caller pays
     * that before extraction starts, so the count starts after it.
     */
    private fun linesReadBy(text: OcrDocumentText): Int {
        val counting = CountingList(text.lines)
        val countedText = text.copy(lines = counting)
        counting.reset()
        extractor.extract(countedText)
        return counting.reads
    }

    /** Counts element reads through both indexing and iteration. */
    private class CountingList<T>(private val delegate: List<T>) : AbstractList<T>() {
        var reads = 0
            private set

        override val size: Int
            get() = delegate.size

        fun reset() {
            reads = 0
        }

        override fun get(index: Int): T {
            reads++
            return delegate[index]
        }
    }

    /** One page of a typical invoice layout, repeated verbatim for every page. */
    private fun repeatedInvoiceLayout(pageCount: Int): OcrDocumentText {
        val lines = mutableListOf<OcrTextLine>()
        var lineIndex = 0
        repeat(pageCount) { page ->
            PAGE_TEMPLATE.forEachIndexed { block, raw ->
                lines += OcrTextLine(
                    raw = raw,
                    normalized = raw.lowercase(),
                    pageIndex = page,
                    blockIndex = block,
                    lineIndex = lineIndex++
                )
            }
        }
        val raw = lines.joinToString("\n") { it.raw }
        return OcrDocumentText(
            rawText = raw,
            extractionReady = raw,
            matchingReady = lines.joinToString(" ") { it.normalized },
            lines = lines
        )
    }

    private companion object {
        const val BASELINE_PAGES = 3

        /** Three pages of at most 40 lines each: the extractor's own page and line budget. */
        const val MAX_BUDGET_READS = 3 * 40

        val PAGE_TEMPLATE: List<String> = buildList {
            add("Seller: Beam Labs GmbH")
            add("Anbieter Strasse 12, 10115 Berlin")
            add("Invoice number: FV-2024-1234")
            add("Invoice date: 15.04.2024")
            add("Reference: REF-2024-88")
            repeat(30) { row ->
                add("Position ${row + 1} service item 1${row % 9}.50 EUR shipped 0${row % 9 + 1}.03.2024")
            }
            add("Subtotal: 1 049.99 EUR")
            add("VAT 19%: 199.50 EUR")
            add("Total due: 1 249.99 EUR")
            add("Contract no: UM-2024-77")
            add("Page footer Beam Labs GmbH")
        }
    }
}
