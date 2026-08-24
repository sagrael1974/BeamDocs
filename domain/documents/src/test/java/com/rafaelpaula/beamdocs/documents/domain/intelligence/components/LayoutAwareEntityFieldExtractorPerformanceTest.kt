package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 4a performance gate.
 *
 * The plan names `qa/signatures/native_45p.pdf` and a synthetic 60-page input with a repeated
 * layout of the same class. Those PDFs live outside version control and `:domain:documents` is a
 * pure JVM module without a PDF text extractor, so the gate reproduces their shape as
 * `OcrDocumentText`: the same repeated invoice layout at 45 and 60 pages.
 *
 * Baseline is the same layout at three pages, which is exactly the page budget of
 * [LayoutAwareEntityFieldExtractor]. The page, line and candidate budgets are what make the
 * extractor independent of document length, so a long document must not cost more than 2x the
 * baseline. The assertion is a ratio, not an absolute duration, so it does not depend on the
 * machine running it.
 */
class LayoutAwareEntityFieldExtractorPerformanceTest {

    private val extractor = LayoutAwareEntityFieldExtractor()

    @Test
    fun `long repeated layout documents stay within twice the baseline cost`() {
        val baseline = repeatedInvoiceLayout(pageCount = BASELINE_PAGES)
        val fortyFivePages = repeatedInvoiceLayout(pageCount = 45)
        val sixtyPages = repeatedInvoiceLayout(pageCount = 60)

        // Every input carries the same first three pages, so bounded extraction must agree.
        val expected = extractor.extract(baseline)
        assertEquals(expected, extractor.extract(fortyFivePages))
        assertEquals(expected, extractor.extract(sixtyPages))

        val baselineNanos = medianExtractionNanos(baseline)
        val fortyFiveNanos = medianExtractionNanos(fortyFivePages)
        val sixtyNanos = medianExtractionNanos(sixtyPages)

        assertWithinBudget("45 pages", fortyFiveNanos, baselineNanos)
        assertWithinBudget("60 pages", sixtyNanos, baselineNanos)
    }

    private fun assertWithinBudget(label: String, measuredNanos: Long, baselineNanos: Long) {
        val allowed = baselineNanos * MAX_BASELINE_FACTOR
        assertTrue(
            "$label extraction took ${measuredNanos / 1_000}us, " +
                "budget is ${allowed / 1_000}us (${MAX_BASELINE_FACTOR}x the " +
                "${baselineNanos / 1_000}us baseline)",
            measuredNanos <= allowed
        )
    }

    private fun medianExtractionNanos(text: OcrDocumentText): Long {
        repeat(WARMUP_RUNS) { extractor.extract(text) }
        val samples = LongArray(MEASURED_RUNS) {
            val start = System.nanoTime()
            extractor.extract(text)
            System.nanoTime() - start
        }
        samples.sort()
        return samples[samples.size / 2]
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
        const val MAX_BASELINE_FACTOR = 2
        const val WARMUP_RUNS = 30
        const val MEASURED_RUNS = 25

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
