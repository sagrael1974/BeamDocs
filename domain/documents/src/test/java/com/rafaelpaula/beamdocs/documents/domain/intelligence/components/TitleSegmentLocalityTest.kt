package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutBuilder
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Structural segments refuse a title only on local evidence (OCR naming quality
 * plan, slice 8b). Each case runs the production composition: extraction blocks,
 * canonical layout, segmenter, cleaner, extractor. A partition is the same lines
 * in the same order, grouped into OCR blocks differently.
 */
class TitleSegmentLocalityTest {

    private val extractor = DocumentTitleCandidateExtractor()
    private val segmenter = OcrStructuralSegmenter()
    private val cleaner = TextCleaner()

    // Regressions from the image smoke (slice 8)

    @Test
    fun `native text in one block keeps the title above a distant account line`() {
        val text = analyzed(BANK_PAGE)

        assertEquals(OcrTextStructuralSegmentType.PAYMENT, text.structuralSegments.single().type)
        assertEquals(TITLE, extractor.extract(text).title)
    }

    @Test
    fun `raster blocks keep the title grouped with the holder and address`() {
        val text = analyzed(*BANK_PAGE.map { listOf(it) }.toTypedArray())

        val address = text.structuralSegments.single { it.type == OcrTextStructuralSegmentType.ADDRESS }
        assertTrue(1 in address.startBlockIndex..address.endBlockIndex)
        assertEquals(TITLE, extractor.extract(text).title)
    }

    @Test
    fun `the bank title survives every partition and an unrelated block`() {
        partitions(BANK_PAGE).forEach { blocks ->
            val candidate = titleCandidate(analyzed(*blocks.toTypedArray()))
            assertTrue("$blocks", candidate.isAdmitted)
        }
    }

    // Direct local evidence still refuses

    @Test
    fun `an address split over several blocks right under the title refuses it`() {
        val text = analyzed(*ADDRESS_PAGE.map { listOf(it) }.toTypedArray())

        assertEquals(
            OcrTextStructuralSegmentType.ADDRESS,
            text.structuralSegments.single { 1 in it.startBlockIndex..it.endBlockIndex }.type
        )
        assertNull(extractor.extract(text).title)
        assertTrue(TitleBlockReason.ADDRESS_LIKE in titleCandidate(text).blocks)
    }

    @Test
    fun `a street line under the title refuses it when the page block is called a table`() {
        val text = analyzed(ADDRESS_PAGE + DATE)

        assertEquals(OcrTextStructuralSegmentType.TABLE_LIKE, text.structuralSegments.single().type)
        assertTrue(TitleBlockReason.ADDRESS_LIKE in titleCandidate(text).blocks)
    }

    @Test
    fun `payment data in one block right under the title refuses it`() {
        val text = analyzed(listOf(BANK), listOf(TITLE, ACCOUNT), listOf(PERSON), listOf(DATE))

        assertEquals(
            OcrTextStructuralSegmentType.PAYMENT,
            text.structuralSegments.single { 1 in it.startBlockIndex..it.endBlockIndex }.type
        )
        assertTrue(TitleBlockReason.PAYMENT_TERMS in titleCandidate(text).blocks)
    }

    @Test
    fun `a payment block of its own right under the title refuses it`() {
        val text = analyzed(listOf(BANK), listOf(TITLE), listOf(ACCOUNT), listOf(PERSON), listOf(DATE))

        assertTrue(TitleBlockReason.PAYMENT_TERMS in titleCandidate(text).blocks)
    }

    @Test
    fun `a title under a recipient header is refused`() {
        val text = analyzed(listOf(BANK), listOf("Odbiorca:", TITLE), listOf(PERSON, STREET, POSTAL_TOWN), listOf(DATE))

        assertNull(extractor.extract(text).title)
        assertTrue(TitleBlockReason.RECIPIENT_CONTEXT in titleCandidate(text).blocks)
    }

    @Test
    fun `a title fused with the holder's address is refused`() {
        val fused = "$TITLE Anna Testowska ul. Klonowa"
        val text = analyzed(listOf(BANK), listOf(fused, POSTAL_TOWN), listOf(DATE))

        assertNull(extractor.extract(text).title)
        assertTrue(TitleBlockReason.ADDRESS_LIKE in titleCandidate(text).blocks)
    }

    @Test
    fun `payment evidence refuses in every partition and with an unrelated block`() {
        partitions(listOf(BANK, TITLE, ACCOUNT, PERSON, DATE)).forEach { blocks ->
            val candidate = titleCandidate(analyzed(*blocks.toTypedArray()))
            assertTrue("$blocks", TitleBlockReason.PAYMENT_TERMS in candidate.blocks)
        }
    }

    /**
     * The segmenter groups at most three consecutive blocks into an address, so
     * one block per line plus an unrelated block leaves the street in body text
     * and nothing refuses the title: the one partition left out here (plan,
     * slice 8b, open decision).
     */
    @Test
    fun `address evidence refuses in every partition the segmenter marks`() {
        partitions(ADDRESS_PAGE)
            .filterNot { blocks -> blocks.size > ADDRESS_PAGE.size }
            .also { assertEquals(5, it.size) }
            .forEach { blocks ->
                val candidate = titleCandidate(analyzed(*blocks.toTypedArray()))
                assertTrue("$blocks", TitleBlockReason.ADDRESS_LIKE in candidate.blocks)
            }
    }

    /**
     * A letterhead puts the issuer's address right above the title (redacted
     * manifest fixture `pl_housing_fees_001`). Without a segment nothing
     * refuses it; a neighbour rule on street words alone broke that fixture.
     */
    @Test
    fun `an issuer address right above the title does not refuse it without a segment`() {
        val text = cleaner.cleanToDocumentText(
            listOf(HOUSING_ISSUER, HOUSING_ISSUER_ADDRESS, HOUSING_TITLE, HOUSING_PERIOD).joinToString("\n")
        )

        assertEquals(HOUSING_TITLE, extractor.extract(text).title)
    }

    // Dates and years next to the title

    @Test
    fun `a date line next to the title is neither an address nor a table`() {
        listOf(DATE, "Data wystawienia: 14.03.2026", "Data wystawienia: 14/03/2026").forEach { date ->
            partitions(listOf(BANK, TITLE, date, PERSON, ACCOUNT)).forEach { blocks ->
                val candidate = titleCandidate(analyzed(*blocks.toTypedArray()))
                assertTrue("$blocks ${candidate.blocks}", candidate.isAdmitted)
            }
        }
    }

    @Test
    fun `a year next to the title is not a postal code`() {
        partitions(listOf(BANK, TITLE, "Okres rozliczeniowy 2025", PERSON, ACCOUNT)).forEach { blocks ->
            val candidate = titleCandidate(analyzed(*blocks.toTypedArray()))
            assertTrue("$blocks ${candidate.blocks}", candidate.isAdmitted)
        }
    }

    @Test
    fun `a European date next to a title with an account word is not an amount`() {
        val text = analyzed(listOf("Corvane Bank", "Account statement", "Issue date: 14.03.2026", "Jordan Pellow", ACCOUNT))

        assertEquals(OcrTextStructuralSegmentType.PAYMENT, text.structuralSegments.single().type)
        assertEquals("Account statement", extractor.extract(text).title)
    }

    @Test
    fun `masking dates keeps real postal codes and table rows refusing`() {
        val postal = analyzed(listOf(BANK, TITLE, POSTAL_TOWN, PERSON, ACCOUNT))
        val german = analyzed(listOf(BANK, TITLE, "12345 Neufeld", PERSON, ACCOUNT))
        val row = analyzed(listOf(BANK, TITLE, "Opłata 2 120,00 PLN", PERSON, ACCOUNT))

        assertTrue(TitleBlockReason.ADDRESS_LIKE in titleCandidate(postal).blocks)
        assertTrue(TitleBlockReason.ADDRESS_LIKE in titleCandidate(german).blocks)
        assertTrue(TitleBlockReason.TABLE_LIKE in titleCandidate(row).blocks)
    }

    // An independent header against a candidate that belongs to the data

    @Test
    fun `a header one line above an IBAN or an address is independent`() {
        listOf(
            listOf(BANK, TITLE, PERSON, ACCOUNT, DATE),
            listOf(BANK, TITLE, PERSON, STREET, POSTAL_TOWN)
        ).forEach { page ->
            partitions(page).forEach { blocks ->
                assertTrue("$blocks", titleCandidate(analyzed(*blocks.toTypedArray())).isAdmitted)
            }
        }
    }

    /** The accepted 8b tightening: an adjacent data line is local evidence, header or not. */
    @Test
    fun `a header directly above an IBAN is refused`() {
        partitions(listOf(BANK, TITLE, ACCOUNT, DATE)).forEach { blocks ->
            assertTrue("$blocks", TitleBlockReason.PAYMENT_TERMS in titleCandidate(analyzed(*blocks.toTypedArray())).blocks)
        }
    }

    @Test
    fun `a candidate inside the payment data is refused`() {
        partitions(listOf(BANK, PERSON, ACCOUNT, TITLE, "Kwota: 120,00 PLN")).forEach { blocks ->
            val candidate = titleCandidate(analyzed(*blocks.toTypedArray()))
            assertTrue("$blocks", TitleBlockReason.PAYMENT_TERMS in candidate.blocks)
        }
    }

    /** One block per line hides the address from the segmenter, as above; those two partitions are left out. */
    @Test
    fun `a candidate inside the recipient data is refused`() {
        partitions(listOf(BANK, DATE, PERSON, TITLE, STREET, POSTAL_TOWN))
            .filterNot { blocks -> blocks.all { it.size == 1 } }
            .also { assertEquals(4, it.size) }
            .forEach { blocks ->
            val candidate = titleCandidate(analyzed(*blocks.toTypedArray()))
            assertTrue("$blocks", TitleBlockReason.ADDRESS_LIKE in candidate.blocks)
        }
    }

    /** One block, one block per line, pairs, and each of those with an unrelated closing block. */
    private fun partitions(page: List<String>): List<List<List<String>>> {
        val base = listOf(listOf(page), page.map { listOf(it) }, page.chunked(2))
        return base + base.map { it + listOf(listOf(UNRELATED)) }
    }

    private fun titleCandidate(text: OcrDocumentText): TitleCandidate =
        extractor.extract(text).candidates.single { it.text.startsWith(TITLE) }

    private fun analyzed(vararg blocks: List<String>): OcrDocumentText {
        val extraction = OcrExtractionResult(
            text = blocks.flatMap { it }.joinToString("\n"),
            coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT),
            blocks = blocks.mapIndexed { blockIndex, lines ->
                OcrExtractedTextBlock(
                    pageIndex = 0,
                    blockIndex = blockIndex,
                    lines = lines.mapIndexed { lineIndex, line -> OcrExtractedTextLine(line, 0, blockIndex, lineIndex) }
                )
            }
        )
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(extraction)
        return cleaner.cleanToDocumentText(extraction).copy(structuralSegments = segmenter.analyze(layout).segments)
    }

    private companion object {
        const val BANK = "Corvane Bank"
        const val TITLE = "Wyciąg z rachunku"
        const val PERSON = "Anna Testowska"
        const val ADDRESS = "ul. Klonowa 12, 00-950 Nowe Pole"
        const val STREET = "ul. Klonowa 12"
        const val POSTAL_TOWN = "00-950 Nowe Pole"
        const val ACCOUNT = "Numer rachunku: PL00 0000 0000 0000 0000 0000 0000"
        const val DATE = "Data wystawienia: 2026-03-14"
        const val UNRELATED = "Dziękujemy za skorzystanie z usług"
        const val HOUSING_ISSUER = "Biuro Obsługi Nieruchomości"
        const val HOUSING_ISSUER_ADDRESS = "ul. Osiedlowa 10, 00-003 Warszawa"
        const val HOUSING_TITLE = "Zawiadomienie o wysokości opłat"
        const val HOUSING_PERIOD = "Miesięczny wymiar opłat od dnia: 2026-06-01"

        /** The image smoke bank template (Polish), in reading order. */
        val BANK_PAGE = listOf(BANK, TITLE, PERSON, ADDRESS, ACCOUNT, DATE)

        /** A title with the holder's address right under it. */
        val ADDRESS_PAGE = listOf(BANK, TITLE, STREET, POSTAL_TOWN)
    }
}
