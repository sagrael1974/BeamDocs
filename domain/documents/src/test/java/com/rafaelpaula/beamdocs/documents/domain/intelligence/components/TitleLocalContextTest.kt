package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutBuilder
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import com.rafaelpaula.beamdocs.documents.domain.naming.PersonNameShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The local context of a title candidate (OCR naming quality plan, slices 8b
 * and 8c). Block cases run the production composition: extraction blocks,
 * canonical layout, segmenter, cleaner, extractor. Every such case holds in
 * every partition: the same lines in the same order grouped into one block,
 * one block per line or pairs, each also with an unrelated closing block.
 * Geometry cases build page-relative line boxes directly.
 */
class TitleLocalContextTest {

    private val extractor = DocumentTitleCandidateExtractor()
    private val segmenter = OcrStructuralSegmenter()
    private val cleaner = TextCleaner()

    // Independent headers (slice 8 regressions and one-sided data)

    @Test
    fun `native text in one block keeps the bank title`() {
        val text = analyzed(BANK_PAGE)

        assertEquals(OcrTextStructuralSegmentType.PAYMENT, text.structuralSegments.single().type)
        assertEquals(TITLE, extractor.extract(text).title)
    }

    @Test
    fun `raster blocks keep the title grouped with the holder and address`() {
        val text = analyzed(*BANK_PAGE.map { listOf(it) }.toTypedArray())

        assertTrue(text.structuralSegments.any { it.type == OcrTextStructuralSegmentType.ADDRESS })
        assertEquals(TITLE, extractor.extract(text).title)
    }

    @Test
    fun `the bank title is admitted in every partition`() = assertAdmittedEverywhere(BANK_PAGE)

    @Test
    fun `an issuer address above and a date below do not enclose the title`() {
        assertAdmittedEverywhere(listOf(BANK, ADDRESS, TITLE, DATE, PERSON))
        assertAdmittedEverywhere(
            listOf(HOUSING_ISSUER, HOUSING_ISSUER_ADDRESS, HOUSING_TITLE, HOUSING_PERIOD, HOUSING_UNIT, HOUSING_FEE),
            HOUSING_TITLE
        )
    }

    @Test
    fun `a header directly above an IBAN is admitted and the IBAN stays out of the name`() {
        partitions(listOf(BANK, TITLE, ACCOUNT, AMOUNT, DATE)).forEach { blocks ->
            val title = extractor.extract(analyzed(*blocks.toTypedArray())).title
            assertEquals("$blocks", TITLE, title)
            assertFalse("$blocks", title!!.contains("PL00"))
        }
    }

    @Test
    fun `a header directly above an address is admitted`() =
        assertAdmittedEverywhere(listOf(BANK, TITLE, STREET, POSTAL_TOWN, DATE))

    @Test
    fun `one-sided data does not confirm a candidate that fails another rule`() {
        partitions(listOf(BANK, "Twój wyciąg z rachunku", ACCOUNT, DATE)).forEach { blocks ->
            val candidate = candidate(analyzed(*blocks.toTypedArray()), "Twój wyciąg z rachunku")
            assertEquals("$blocks", setOf(TitleBlockReason.READER_ADDRESS), candidate.blocks)
        }
    }

    // Candidates that belong to the data

    @Test
    fun `a candidate inside the recipient data is refused`() =
        assertRefusedEverywhere(listOf(BANK, DATE, PERSON, TITLE, STREET, POSTAL_TOWN), TitleBlockReason.ADDRESS_LIKE)

    @Test
    fun `a candidate between the street and the town is refused`() =
        assertRefusedEverywhere(listOf(BANK, PERSON, STREET, TITLE, POSTAL_TOWN, DATE), TitleBlockReason.ADDRESS_LIKE)

    @Test
    fun `a candidate inside the payment data is refused`() =
        assertRefusedEverywhere(listOf(BANK, PERSON, ACCOUNT, TITLE, AMOUNT), TitleBlockReason.PAYMENT_TERMS)

    @Test
    fun `a candidate between table rows is refused`() =
        assertRefusedEverywhere(listOf(BANK, ROW, TITLE, "Fundusz remontowy 1 80,00 PLN", DATE), TitleBlockReason.TABLE_LIKE)

    @Test
    fun `a title under a recipient label is refused`() =
        assertRefusedEverywhere(listOf(BANK, "Odbiorca:", TITLE, PERSON, DATE), TitleBlockReason.RECIPIENT_CONTEXT)

    @Test
    fun `a title fused with the holder's address is refused`() {
        val fused = "$TITLE Anna Testowska ul. Klonowa"
        assertRefusedEverywhere(listOf(BANK, fused, DATE), TitleBlockReason.ADDRESS_LIKE, fused)
    }

    @Test
    fun `a person above and a date below do not enclose the title`() =
        assertAdmittedEverywhere(listOf(BANK, PERSON, TITLE, DATE, ACCOUNT))

    // Dates and years

    @Test
    fun `a date below the title is neither an address nor a table row`() {
        listOf(DATE, "Data wystawienia: 14.03.2026", "Data wystawienia: 14/03/2026").forEach { date ->
            assertAdmittedEverywhere(listOf(BANK, PERSON, STREET, TITLE, date, ACCOUNT))
            assertAdmittedEverywhere(listOf(BANK, ROW, TITLE, date, ACCOUNT))
        }
    }

    @Test
    fun `a year with a period word is a date, not a postal code`() {
        assertAdmittedEverywhere(listOf(BANK, PERSON, TITLE, "Okres rozliczeniowy 2025", ACCOUNT))
        assertAdmittedEverywhere(listOf(BANK, PERSON, TITLE, "Rok 2011", ACCOUNT))
    }

    @Test
    fun `a postal code in the year range keeps its address evidence`() {
        assertRefusedEverywhere(listOf(BANK, PERSON, TITLE, "2011 AB Haarlem", DATE), TitleBlockReason.ADDRESS_LIKE)
    }

    @Test
    fun `dates are masked, and a bare year only in a date context`() {
        assertEquals("Data:  ", OcrStructuralSignals.withoutDates("Data: 14.03.2026"))
        assertEquals("Okres  ", OcrStructuralSignals.withoutDates("Okres 2025"))
        assertEquals("  r.", OcrStructuralSignals.withoutDates("2025 r."))
        assertEquals("2011 AB Haarlem", OcrStructuralSignals.withoutDates("2011 AB Haarlem"))
        assertEquals("00-950 Nowe Pole", OcrStructuralSignals.withoutDates("00-950 Nowe Pole"))
    }

    @Test
    fun `real postal codes and table rows stay data`() {
        assertEquals(TitleLocalContext.LineKind.ADDRESS, TitleLocalContext.kind(POSTAL_TOWN))
        assertEquals(TitleLocalContext.LineKind.ADDRESS, TitleLocalContext.kind("12345 Neufeld"))
        assertEquals(TitleLocalContext.LineKind.ADDRESS, TitleLocalContext.kind("12 Harrow Lane, Testbury TB1 2XY"))
        assertEquals(TitleLocalContext.LineKind.ADDRESS, TitleLocalContext.kind("Lindenweg 12, 12345 Neufeld"))
        assertEquals(TitleLocalContext.LineKind.AMOUNT, TitleLocalContext.kind(ROW))
        assertEquals(TitleLocalContext.LineKind.PAYMENT, TitleLocalContext.kind(ACCOUNT))
        assertEquals(TitleLocalContext.LineKind.PERSON, TitleLocalContext.kind(PERSON))
        assertEquals(TitleLocalContext.LineKind.OTHER, TitleLocalContext.kind(BANK))
        assertEquals(TitleLocalContext.LineKind.DATE, TitleLocalContext.kind(DATE))
    }

    // Incomplete and differently split addresses

    @Test
    fun `a street without a number still reads as an address`() {
        assertEquals(TitleLocalContext.LineKind.ADDRESS, TitleLocalContext.kind("ul. Klonowa"))
        assertEquals(TitleLocalContext.LineKind.ADDRESS, TitleLocalContext.kind("Harrow Lane"))
        assertRefusedEverywhere(listOf(BANK, PERSON, TITLE, "ul. Klonowa", DATE), TitleBlockReason.ADDRESS_LIKE)
    }

    @Test
    fun `a German street with sharp s reads as an address`() {
        assertEquals(TitleLocalContext.LineKind.ADDRESS, TitleLocalContext.kind("Musterstraße 5"))
        assertEquals(TitleLocalContext.LineKind.ADDRESS, TitleLocalContext.kind("Hauptstraße 12, 12345 Neufeld"))
        assertEquals(TitleLocalContext.LineKind.ADDRESS, TitleLocalContext.kind("Große Straße 3"))
        assertRefusedEverywhere(listOf(BANK, PERSON, TITLE, "Musterstraße 5", DATE), TitleBlockReason.ADDRESS_LIKE)
    }

    @Test
    fun `an address split town first still encloses the title`() {
        assertRefusedEverywhere(listOf(BANK, POSTAL_TOWN, TITLE, STREET, DATE), TitleBlockReason.ADDRESS_LIKE)
        assertRefusedEverywhere(listOf(BANK, PERSON, TITLE, "12 Harrow Lane", DATE), TitleBlockReason.ADDRESS_LIKE)
    }

    /**
     * Known limits, pinned so a change is deliberate: without a street word or
     * a postal code followed by a town the line is not address evidence. A bare
     * code reads as a number row, a street compound needs its house number
     * (`Lindenweg` alone may be a company), and a town alone has the shape of a
     * name, which never closes an address from below.
     */
    @Test
    fun `address fragments without a street word or postal town are not address evidence`() {
        assertEquals(TitleLocalContext.LineKind.TABLE_ROW, TitleLocalContext.kind("00-950"))
        assertEquals(TitleLocalContext.LineKind.OTHER, TitleLocalContext.kind("Klonowa 12"))
        assertEquals(TitleLocalContext.LineKind.OTHER, TitleLocalContext.kind("Lindenweg"))
        assertEquals(TitleLocalContext.LineKind.PERSON, TitleLocalContext.kind("Nowe Pole"))
        assertEquals(TitleLocalContext.LineKind.OTHER, TitleLocalContext.kind("Testbury TB1 2XY"))

        assertAdmittedEverywhere(listOf(BANK, PERSON, TITLE, "00-950", DATE))
        assertAdmittedEverywhere(listOf(BANK, STREET, TITLE, "Nowe Pole", DATE))
        assertAdmittedEverywhere(listOf(BANK, "Klonowa 12", TITLE, POSTAL_TOWN, DATE))
        assertAdmittedEverywhere(listOf(BANK, "12 Harrow Lane", TITLE, "Testbury TB1 2XY", DATE))
    }

    // Name shapes

    @Test
    fun `a hyphenated name reads as a person`() {
        assertEquals(TitleLocalContext.LineKind.PERSON, TitleLocalContext.kind("Anna-Maria Testowska"))
        assertRefusedEverywhere(listOf(BANK, "Anna-Maria Testowska", TITLE, STREET, DATE), TitleBlockReason.ADDRESS_LIKE)
    }

    @Test
    fun `a name in capitals or with an initial is a weak person shape`() {
        WEAK_NAMES.forEach { name ->
            assertEquals(name, TitleLocalContext.LineKind.WEAK_PERSON, TitleLocalContext.kind(name))
            assertEquals(name, PersonNameShape.Strength.WEAK, PersonNameShape.strength(name))
            assertFalse("privacy rule unchanged: $name", PersonNameShape.looksLikePersonName(name))
        }
        assertEquals(PersonNameShape.Strength.STRONG, PersonNameShape.strength(PERSON))
        assertEquals(TitleLocalContext.LineKind.OTHER, TitleLocalContext.kind("BIURO OBSŁUGI NIERUCHOMOŚCI"))
        assertEquals(TitleLocalContext.LineKind.OTHER, TitleLocalContext.kind("WYCIĄG Z RACHUNKU"))
    }

    @Test
    fun `a candidate inside recipient data under a weak name is refused`() {
        WEAK_NAMES.forEach { name ->
            assertRefusedEverywhere(listOf(BANK, DATE, name, TITLE, STREET, POSTAL_TOWN), TitleBlockReason.ADDRESS_LIKE)
        }
    }

    /** A weak shape alone never decides: one address line below is not a recipient block. */
    @Test
    fun `a weak name above a one-line address does not enclose the title`() {
        WEAK_NAMES.forEach { name -> assertAdmittedEverywhere(listOf(BANK, name, TITLE, STREET, DATE)) }
    }

    @Test
    fun `a title between a firm header in capitals and the issuer address is admitted`() {
        assertAdmittedEverywhere(listOf(FIRM_HEADER, TITLE, HOUSING_ISSUER_ADDRESS, DATE))
        assertAdmittedEverywhere(listOf("BIURO OBSŁUGI NIERUCHOMOŚCI", TITLE, STREET, POSTAL_TOWN, DATE))
    }

    /**
     * Known limit, pinned: a firm header in capitals with no institution word
     * over a two-line address has the same signals as a recipient block.
     */
    @Test
    fun `a firm header without an institution word over a two-line address reads as a recipient`() =
        assertRefusedEverywhere(listOf(FIRM_HEADER, TITLE, STREET, POSTAL_TOWN, DATE), TitleBlockReason.ADDRESS_LIKE)

    // Geometry

    /** A title set larger than the body, with the leading its size brings. */
    @Test
    fun `a large title inside the recipient block is still enclosed`() {
        val title = 1.8f * LINE_HEIGHT
        val lines = listOf(
            geo(BANK, 0, top = 0.05f),
            geo(PERSON, 1, top = 0.10f),
            geo(TITLE, 2, top = 0.10f + 2.4f * LINE_HEIGHT - (title - LINE_HEIGHT) / 2, height = title),
            geo(STREET, 3, top = 0.10f + 4.8f * LINE_HEIGHT)
        )

        assertTrue(TitleBlockReason.ADDRESS_LIKE in candidate(structured(lines)).blocks)
    }

    @Test
    fun `a large title with a blank line above and below is not enclosed`() {
        val title = 1.8f * LINE_HEIGHT
        val lines = listOf(
            geo(BANK, 0, top = 0.05f),
            geo(PERSON, 1, top = 0.10f),
            geo(TITLE, 2, top = 0.10f + 4f * LINE_HEIGHT - (title - LINE_HEIGHT) / 2, height = title),
            geo(STREET, 3, top = 0.10f + 8f * LINE_HEIGHT)
        )

        assertEquals(TITLE, extractor.extract(structured(lines)).title)
    }

    @Test
    fun `a blank line on one side leaves one-sided data`() {
        fun page(gapAbove: Float, gapBelow: Float) = listOf(
            geo(BANK, 0, top = 0.05f),
            geo(PERSON, 1, top = 0.10f),
            geo(TITLE, 2, top = 0.10f + gapAbove * LINE_HEIGHT),
            geo(STREET, 3, top = 0.10f + (gapAbove + gapBelow) * LINE_HEIGHT)
        )

        assertEquals(TITLE, extractor.extract(structured(page(gapAbove = 4f, gapBelow = 2f))).title)
        assertEquals(TITLE, extractor.extract(structured(page(gapAbove = 2f, gapBelow = 4f))).title)
    }

    /** Small print keeps its own, tighter pitch; the average box height scales the gap. */
    @Test
    fun `neighbours in smaller print still enclose at their own pitch`() {
        val small = 0.7f * LINE_HEIGHT
        val gap = 2f * (LINE_HEIGHT + small) / 2
        val lines = listOf(
            geo(BANK, 0, top = 0.05f),
            geo(PERSON, 1, top = 0.10f, height = small),
            geo(TITLE, 2, top = 0.10f + small / 2 + gap - LINE_HEIGHT / 2),
            geo(STREET, 3, top = 0.10f + small / 2 + 2 * gap - small / 2, height = small)
        )

        assertTrue(TitleBlockReason.ADDRESS_LIKE in candidate(structured(lines)).blocks)
    }

    @Test
    fun `a recipient block in another column does not enclose the title`() {
        val lines = listOf(
            geo(BANK, 0, left = 0.1f, top = 0.05f, right = 0.4f),
            geo(PERSON, 1, left = 0.6f, top = 0.10f, right = 0.9f),
            geo(TITLE, 2, left = 0.1f, top = 0.12f, right = 0.4f),
            geo(STREET, 3, left = 0.6f, top = 0.13f, right = 0.9f)
        )

        assertEquals(TITLE, extractor.extract(structured(lines)).title)
        assertTrue(TitleBlockReason.ADDRESS_LIKE in candidate(structured(lines.map { it.copy(bounds = null) })).blocks)
    }

    @Test
    fun `a title separated from the data by a gap is not enclosed`() {
        val separated = listOf(
            geo(BANK, 0, top = 0.05f),
            geo(PERSON, 1, top = 0.10f),
            geo(TITLE, 2, top = 0.20f),
            geo(STREET, 3, top = 0.30f)
        )
        val tight = listOf(
            geo(BANK, 0, top = 0.05f),
            geo(PERSON, 1, top = 0.10f),
            geo(TITLE, 2, top = 0.12f),
            geo(STREET, 3, top = 0.14f)
        )

        assertEquals(TITLE, extractor.extract(structured(separated)).title)
        assertTrue(TitleBlockReason.ADDRESS_LIKE in candidate(structured(tight)).blocks)
    }

    /** OCR boxes are about half the line pitch at wide spacing; a blank line doubles the pitch. */
    @Test
    fun `wide line spacing still encloses, a blank line separates`() {
        fun page(pitch: Float) = listOf(
            geo(BANK, 0, top = 0.05f),
            geo(PERSON, 1, top = 0.10f),
            geo(TITLE, 2, top = 0.10f + pitch),
            geo(STREET, 3, top = 0.10f + 2 * pitch)
        )

        assertTrue(TitleBlockReason.ADDRESS_LIKE in candidate(structured(page(pitch = 2.0f * LINE_HEIGHT))).blocks)
        assertEquals(TITLE, extractor.extract(structured(page(pitch = 2.8f * LINE_HEIGHT))).title)
    }

    private fun assertAdmittedEverywhere(page: List<String>, title: String = TITLE) {
        partitions(page).forEach { blocks ->
            val candidate = candidate(analyzed(*blocks.toTypedArray()), title)
            assertTrue("$blocks ${candidate.blocks}", candidate.isAdmitted)
        }
    }

    private fun assertRefusedEverywhere(page: List<String>, reason: TitleBlockReason, title: String = TITLE) {
        partitions(page).forEach { blocks ->
            val candidate = candidate(analyzed(*blocks.toTypedArray()), title)
            assertTrue("$blocks ${candidate.blocks}", reason in candidate.blocks)
        }
    }

    /** One block, one block per line, pairs, and each of those with an unrelated closing block. */
    private fun partitions(page: List<String>): List<List<List<String>>> {
        val base = listOf(listOf(page), page.map { listOf(it) }, page.chunked(2))
        return (base + base.map { it + listOf(listOf(UNRELATED)) }).also { assertEquals(6, it.size) }
    }

    private fun candidate(text: OcrDocumentText, title: String = TITLE): TitleCandidate =
        extractor.extract(text).candidates.single { it.text.startsWith(title) }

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

    private fun geo(
        raw: String,
        index: Int,
        left: Float = 0.1f,
        top: Float,
        right: Float = 0.6f,
        height: Float = LINE_HEIGHT
    ) = OcrTextLine(
        raw = raw,
        normalized = raw.lowercase(),
        pageIndex = 0,
        blockIndex = index,
        lineIndex = index,
        bounds = OcrRelativeBounds(left, top, right, top + height)
    )

    private fun structured(lines: List<OcrTextLine>) = OcrDocumentText(
        rawText = lines.joinToString("\n") { it.raw },
        extractionReady = lines.joinToString(" ") { it.raw },
        matchingReady = lines.joinToString(" ") { it.normalized },
        lines = lines
    )

    private companion object {
        const val LINE_HEIGHT = 0.015f
        const val BANK = "Corvane Bank"
        const val TITLE = "Wyciąg z rachunku"
        const val PERSON = "Anna Testowska"
        const val ADDRESS = "ul. Klonowa 12, 00-950 Nowe Pole"
        const val STREET = "ul. Klonowa 12"
        const val POSTAL_TOWN = "00-950 Nowe Pole"
        const val ACCOUNT = "Numer rachunku: PL00 0000 0000 0000 0000 0000 0000"
        const val AMOUNT = "Kwota: 120,00 PLN"
        const val ROW = "Opłata 2 120,00 PLN"
        const val DATE = "Data wystawienia: 2026-03-14"
        const val UNRELATED = "Dziękujemy za skorzystanie z usług"
        const val FIRM_HEADER = "ZIELONA DOLINA"
        val WEAK_NAMES = listOf("ANNA TESTOWSKA", "A. Testowska", "Anna T.")

        /** The redacted manifest fixture `pl_housing_fees_001`, first lines. */
        const val HOUSING_ISSUER = "Biuro Obsługi Nieruchomości"
        const val HOUSING_ISSUER_ADDRESS = "ul. Osiedlowa 10, 00-003 Warszawa"
        const val HOUSING_TITLE = "Zawiadomienie o wysokości opłat"
        const val HOUSING_PERIOD = "Miesięczny wymiar opłat od dnia: 2026-06-01"
        const val HOUSING_UNIT = "Lokal: ul. Mieszkaniowa 1/12, 00-003 Warszawa"
        const val HOUSING_FEE = "Eksploatacja podstawowa: 150.00 PLN"

        /** The image smoke bank template (Polish), in reading order. */
        val BANK_PAGE = listOf(BANK, TITLE, PERSON, ADDRESS, ACCOUNT, DATE)
    }
}
