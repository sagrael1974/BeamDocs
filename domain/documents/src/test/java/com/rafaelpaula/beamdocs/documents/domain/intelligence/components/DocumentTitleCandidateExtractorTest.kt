package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBox
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedPageGeometry
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTitleCandidateExtractorTest {

    private val extractor = DocumentTitleCandidateExtractor()
    private val cleaner = TextCleaner()

    // Headers

    @Test
    fun `a family title under the issuer is the title`() {
        val result = extract("Aquaro", "Rozliczenie mediów", "Okres rozliczeniowy 2025", "Anna Testowska")

        assertEquals("Rozliczenie mediów", result.title)
    }

    @Test
    fun `German compounds are recognized as title families`() {
        assertEquals("Nebenkostenabrechnung", extract("Aquaro", "Nebenkostenabrechnung").title)
        assertEquals("Grundsteuerbescheid", extract("Grundsteuerbescheid", "Steuerjahr 2026").title)
    }

    @Test
    fun `display keeps accents and apostrophes and joins spacing`() {
        assertEquals("Lettre d'orientation", extract("Lettre  d'orientation").title)
    }

    @Test
    fun `position alone never makes a title`() {
        val result = extract("Shopping for the weekend", "milk, bread, apples")

        assertNull(result.title)
        assertTrue(result.candidates.isEmpty())
    }

    @Test
    fun `a generic header with a number is not a concrete title`() {
        val result = extract("Kestrel Media", "Faktura VAT nr FV/12/2026", "Data wystawienia: 2026-03-14")

        assertNull(result.title)
    }

    @Test
    fun `bare generic labels do not count as competing titles`() {
        assertNull(extract("Invoice", "Contract", "Draft for review").title)
    }

    @Test
    fun `receipt headers are not title families`() {
        assertNull(extract("PARAGON FISKALNY", "Chleb razowy 1 x 4,20").title)
    }

    // Refusals

    @Test
    fun `field labels and values are refused`() {
        val result = extract("Account number: GB00 TEST 0000", "Settlement period 2025")

        assertNull(result.title)
        assertTrue(result.candidates.all { TitleBlockReason.FIELD_VALUE in it.blocks })
    }

    @Test
    fun `a sentence fragment that runs into the body is refused`() {
        val result = extract("Brightmoor", "Potwierdzenie zatrudnienia dla", "Anna Testowska")

        assertNull(result.title)
        assertTrue(TitleBlockReason.BODY_ONLY in result.candidates.single().blocks)
    }

    @Test
    fun `a line after a recipient label is refused`() {
        val result = extract("Kestrel Media", "Bill to:", "Rechnungsabteilung Nord")

        assertNull(result.title)
        assertTrue(result.candidates.any { TitleBlockReason.RECIPIENT_CONTEXT in it.blocks })
    }

    @Test
    fun `address and payment lines are refused`() {
        val address = extract("ul. Umowy Społecznej")
        val payment = extract("Rechnung zahlbar ohne Abzug")

        assertNull(address.title)
        assertTrue(address.candidates.single().blocks.contains(TitleBlockReason.ADDRESS_LIKE))
        assertNull(payment.title)
        assertTrue(payment.candidates.single().blocks.contains(TitleBlockReason.PAYMENT_TERMS))
    }

    @Test
    fun `an organization line with a legal form is refused`() {
        val result = extract("Allianz Versicherungs GmbH")

        assertNull(result.title)
        assertTrue(TitleBlockReason.ORGANIZATION_NAME in result.candidates.single().blocks)
    }

    @Test
    fun `a sensitive detail line is refused`() {
        val result = extract("Hospital discharge report oncology ward")

        assertTrue(result.candidates.single().blocks.contains(TitleBlockReason.SENSITIVE_DETAIL))
        assertNull(result.title)
    }

    @Test
    fun `a line that speaks to the reader is refused`() {
        listOf("Przeglądaj swoje polisy w portalu Klienta", "Check your policy online", "Consultez votre contrat")
            .forEach { copy ->
                val result = extract("InterRisk", copy)

                assertNull(copy, result.title)
                assertTrue(copy, TitleBlockReason.READER_ADDRESS in result.candidates.single().blocks)
            }
    }

    @Test
    fun `lines past the header zone are body only`() {
        val filler = (1..15).map { "Zeile $it" }
        val result = extract(*(filler + "Kontoauszug").toTypedArray())

        assertNull(result.title)
        assertEquals(setOf(TitleBlockReason.BODY_ONLY), result.candidates.single().blocks)
    }

    @Test
    fun `letterhead data does not use up the header zone`() {
        val letterhead = listOf(
            "ul. Klonowa 12, 00-950 Nowe Pole", "Data wystawienia: 2026-03-14", "Nabywca:",
            "ul. Lipowa 3, 00-951 Nowe Pole", "Do zapłaty: PLN 1 284,50", "Data doręczenia: 2026-03-16",
            "ul. Klonowa 12, 00-950 Nowe Pole", "Data wysłania: 2026-03-15", "Termin płatności: 2026-03-30",
            "ul. Polna 8, 00-952 Nowe Pole"
        )
        val text = (1..7).map { "Urząd Miasta Nowe Pole" }
        val result = extract(*(letterhead + text + "Decyzja w sprawie podatku od nieruchomości").toTypedArray())

        assertEquals("Decyzja w sprawie podatku od nieruchomości", result.title)
    }

    @Test
    fun `a family word after fifteen lines of text stays body only behind a letterhead`() {
        val letterhead = listOf("ul. Klonowa 12, 00-950 Nowe Pole", "Data wystawienia: 2026-03-14", "Nabywca:")
        val text = (1..15).map { "Zeile $it" }
        val result = extract(*(letterhead + text + "Kontoauszug").toTypedArray())

        assertNull(result.title)
        assertEquals(setOf(TitleBlockReason.BODY_ONLY), result.candidates.single().blocks)
    }

    @Test
    fun `lines that read as names count as text in the header zone`() {
        val nouns = (1..15).map { "Einkauf Wochenende" }
        val result = extract(*(nouns + "Kontoauszug").toTypedArray())

        assertNull(result.title)
        assertTrue(TitleBlockReason.BODY_ONLY in result.candidates.single().blocks)
    }

    @Test
    fun `two different admitted titles are ambiguous and yield none`() {
        val result = extract("Kontoauszug", "Nebenkostenabrechnung")

        assertTrue(result.isAmbiguous)
        assertEquals(TitleAbstention.AMBIGUOUS_CANDIDATES, result.abstention)
        assertNull(result.title)
        assertNull(result.confidence)
    }

    @Test
    fun `the same title twice is not ambiguous`() {
        val result = extract("Kontoauszug", "KONTOAUSZUG")

        assertFalse(result.isAmbiguous)
        assertEquals("Kontoauszug", result.title)
    }

    // Ranking

    @Test
    fun `an admitted title carries its ranking confidence`() {
        val result = extract("Aquaro", "Rozliczenie mediów")

        assertNotNull(result.confidence)
        assertTrue(result.confidence!!.value >= DocumentTitleCandidateExtractor.ADMISSION_THRESHOLD)
        assertNull(result.abstention)
    }

    @Test
    fun `a header-box title that leads by the margin wins over a lower title`() {
        val filler = (1..8).map { index -> line("Zeile $index", block = index, index = index) }
        val result = extractor.extract(
            structured(
                line("Nebenkostenabrechnung", block = 0, index = 0, bounds = OcrRelativeBounds(0.1f, 0.05f, 0.5f, 0.08f)),
                *filler.toTypedArray(),
                line(
                    "Bestätigung über die jährliche Abrechnung der Nebenkosten",
                    block = 9,
                    index = 9,
                    bounds = OcrRelativeBounds(0.1f, 0.45f, 0.9f, 0.48f)
                )
            )
        )

        assertEquals("Nebenkostenabrechnung", result.title)
        assertEquals(2, result.candidates.count { it.isAdmitted })
    }

    @Test
    fun `a near tie between different titles abstains`() {
        val result = extractor.extract(
            structured(
                line("Nebenkostenabrechnung", block = 0, index = 0, bounds = OcrRelativeBounds(0.1f, 0.05f, 0.5f, 0.08f)),
                line("Kontoauszug", block = 1, index = 1, bounds = OcrRelativeBounds(0.1f, 0.4f, 0.5f, 0.43f))
            )
        )

        assertNull(result.title)
        assertEquals(TitleAbstention.AMBIGUOUS_CANDIDATES, result.abstention)
    }

    @Test
    fun `a lone title below the admission threshold abstains`() {
        val filler = (0..7).map { index -> line("Zeile $index", block = index, index = index) }
        val result = extractor.extract(
            structured(
                *filler.toTypedArray(),
                line("Neue Bestätigung zur Kündigung", block = 8, index = 8),
                line("der alten Wohnung", block = 8, index = 9)
            )
        )

        assertEquals(1, result.candidates.count { it.isAdmitted })
        assertNull(result.title)
        assertEquals(TitleAbstention.LOW_CONFIDENCE, result.abstention)
    }

    @Test
    fun `a standalone title must head the page`() {
        val headed = extractor.extractStandalone(clean("Brightmoor", "Świadectwo pracy", "Anna Testowska"))
        val lower = extractor.extractStandalone(clean("Memo", "Budget", "Liste", "Rappel banque ferme vendredi"))

        assertEquals("Świadectwo pracy", headed.title)
        assertNull(lower.title)
        assertEquals(TitleAbstention.NOT_IN_HEADER, lower.abstention)
        assertEquals("Rappel banque ferme vendredi", extractor.extract(clean("Memo", "Budget", "Liste", "Rappel banque ferme vendredi")).title)
    }

    // Joining

    @Test
    fun `two lines of one block join when the second continues in lowercase`() {
        val text = structured(
            line("Umowa najmu", block = 0, index = 0),
            line("lokalu mieszkalnego", block = 0, index = 1)
        )

        val result = extractor.extract(text)

        assertEquals("Umowa najmu lokalu mieszkalnego", result.title)
        assertTrue(TitleEvidence.JOINED_LINES in result.candidates.single().evidence)
    }

    @Test
    fun `lines of different blocks never join`() {
        val text = structured(
            line("Umowa najmu", block = 0, index = 0),
            line("lokalu mieszkalnego", block = 1, index = 1)
        )

        assertEquals("Umowa najmu", extractor.extract(text).title)
    }

    @Test
    fun `at most two lines join`() {
        val text = structured(
            line("Rozliczenie kosztów za", block = 0, index = 0),
            line("media i ogrzewanie", block = 0, index = 1),
            line("lokalu numer siedem", block = 0, index = 2)
        )

        val result = extractor.extract(text)

        assertEquals("Rozliczenie kosztów za media i ogrzewanie", result.title)
        assertEquals(2, result.candidates.single().lineCount)
    }

    // Geometry

    @Test
    fun `a top line gains evidence and a lower-half line is body`() {
        val top = structured(line("Kontoauszug", block = 0, index = 0, bounds = OcrRelativeBounds(0.1f, 0.05f, 0.5f, 0.08f)))
        val low = structured(line("Kontoauszug", block = 0, index = 0, bounds = OcrRelativeBounds(0.1f, 0.7f, 0.5f, 0.73f)))

        assertTrue(TitleEvidence.TOP_OF_PAGE in extractor.extract(top).candidates.single().evidence)
        assertNull(extractor.extract(low).title)
        assertTrue(TitleBlockReason.BODY_ONLY in extractor.extract(low).candidates.single().blocks)
    }

    @Test
    fun `missing geometry falls back to line order without top evidence`() {
        val result = extractor.extract(structured(line("Kontoauszug", block = 0, index = 0)))

        assertEquals("Kontoauszug", result.title)
        assertFalse(TitleEvidence.TOP_OF_PAGE in result.candidates.single().evidence)
    }

    @Test
    fun `only the first page is read`() {
        val text = structured(
            line("Aquaro", block = 0, index = 0, page = 0),
            line("Kontoauszug", block = 0, index = 1, page = 1)
        )

        assertNull(extractor.extract(text).title)
    }

    @Test
    fun `relative bounds come from the page size`() {
        val bounds = OcrRelativeBounds.fromPage(100f, 50f, 500f, 90f, pageWidth = 1000, pageHeight = 1000)

        assertNotNull(bounds)
        assertEquals(0.1f, bounds!!.left, 0.0001f)
        assertEquals(0.05f, bounds.top, 0.0001f)
    }

    @Test
    fun `invalid geometry is no geometry`() {
        assertNull(OcrRelativeBounds.fromPage(0f, 0f, 10f, 10f, pageWidth = 0, pageHeight = 100))
        assertNull(OcrRelativeBounds.fromPage(50f, 10f, 20f, 30f, pageWidth = 100, pageHeight = 100))
        assertNull(OcrRelativeBounds.fromPage(0f, 0f, 400f, 10f, pageWidth = 100, pageHeight = 100))
        assertNull(OcrRelativeBounds.fromPage(Float.NaN, 0f, 10f, 10f, pageWidth = 100, pageHeight = 100))
    }

    @Test
    fun `the cleaner carries page-relative line bounds into the domain input`() {
        val extraction = OcrExtractionResult(
            text = "Kontoauszug\nAquaro",
            coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT),
            blocks = listOf(
                OcrExtractedTextBlock(
                    pageIndex = 0,
                    blockIndex = 0,
                    lines = listOf(
                        OcrExtractedTextLine("Kontoauszug", 0, 0, 0, bounds = CanonicalOcrBox(100f, 40f, 600f, 80f)),
                        OcrExtractedTextLine("Aquaro", 0, 0, 1)
                    )
                )
            ),
            pageGeometry = listOf(OcrExtractedPageGeometry(0, width = 1000, height = 2000, coordUnit = "BITMAP_PX"))
        )

        val lines = cleaner.cleanToDocumentText(extraction).lines

        assertEquals(0.02f, lines[0].bounds!!.top, 0.0001f)
        assertNull(lines[1].bounds)
    }

    private fun extract(vararg lines: String): TitleExtraction = extractor.extract(clean(*lines))

    private fun clean(vararg lines: String): OcrDocumentText = cleaner.cleanToDocumentText(lines.joinToString("\n"))

    private fun line(
        raw: String,
        block: Int,
        index: Int,
        page: Int = 0,
        bounds: OcrRelativeBounds? = null
    ) = OcrTextLine(raw = raw, normalized = raw.lowercase(), pageIndex = page, blockIndex = block, lineIndex = index, bounds = bounds)

    private fun structured(vararg lines: OcrTextLine) = OcrDocumentText(
        rawText = lines.joinToString("\n") { it.raw },
        extractionReady = lines.joinToString(" ") { it.raw },
        matchingReady = lines.joinToString(" ") { it.normalized },
        lines = lines.toList()
    )
}
