package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.EvidenceType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegment
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityScope
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentCandidateExtractorTest {

    private val textCleaner = TextCleaner()
    private val extractor = DocumentCandidateExtractor(
        DocumentTypeClassifier(),
        DocumentEntityExtractor()
    )
    private val entityReader = OcrTextEntityReader.default()

    @Test
    fun `a document without type evidence keeps only its ranked title and sensitivity`() {
        val text = textCleaner.cleanToDocumentText(
            listOf("Brightmoor", "Świadectwo pracy", "Anna Testowska", "Data wystawienia: 2026-03-14")
                .joinToString("\n")
        )
        val result = extractor.extract(text, entityReader.read(text).entities)
        val entities = result.selected.entities

        assertEquals(DocumentType.OTHER, result.selected.type)
        assertEquals("Świadectwo pracy", entities.documentTitle)
        assertNotNull(entities.documentTitleConfidence)
        assertNull(entities.issuer)
        assertNull(entities.issuerConfidence)
        assertNull(entities.date)
        assertNull(entities.documentNumber)
        assertNull(entities.amount)
    }

    @Test
    fun `a family word below the header of a document without type evidence is not a title`() {
        val text = textCleaner.cleanToDocumentText(
            listOf("Memo personnel jardin", "Budget du mois", "Liste du week-end", "Rappel banque ferme vendredi")
                .joinToString("\n")
        )
        val result = extractor.extract(text, entityReader.read(text).entities)

        assertEquals(DocumentType.OTHER, result.selected.type)
        assertNull(result.selected.entities.documentTitle)
    }

    @Test
    fun `should select postal authorization as official letter candidate`() {
        val result = extractor.extract(cleanFixture("pl_postal_authorization.txt"))

        assertEquals(DocumentType.OFFICIAL_LETTER, result.selected.type)
        assertTrue(result.selected.isSelected)
        assertTrue(result.candidates.any { it.type == DocumentType.OFFICIAL_LETTER })
        assertEquals("Poczta Polska", result.selected.entities.issuer)
        assertEquals("Pelnomocnictwo pocztowe", result.selected.entities.documentTitle)
    }

    @Test
    fun `should keep debt registry notice above generic bank candidate`() {
        val result = extractor.extract(cleanFixture("pl_debt_registry_notice.txt"))

        assertEquals(DocumentType.OFFICIAL_LETTER, result.selected.type)
        assertEquals("BIG InfoMonitor", result.selected.entities.issuer)
        assertEquals(
            "Powiadomienie o wpisaniu do rejestru dluznikow",
            result.selected.entities.documentTitle
        )

        val bankCandidate = result.candidates.firstOrNull { it.type == DocumentType.BANK }
        assertNotNull("Debt notice should retain bank as an alternate candidate", bankCandidate)
        assertTrue(
            "Bank alternate candidate should carry context penalties",
            bankCandidate!!.penalties.isNotEmpty()
        )
    }

    @Test
    fun `should select BNP disposition as bank candidate`() {
        val result = extractor.extract(cleanFixture("bnp_death_disposition.txt"))

        assertEquals(DocumentType.BANK, result.selected.type)
        assertTrue(result.selected.isSelected)
        assertEquals("Dyspozycja wkladow na wypadek smierci", result.selected.entities.documentTitle)
        assertTrue(
            "Selected candidate should carry bank evidence",
            result.selected.evidence.any { it.documentType == DocumentType.BANK }
        )
    }

    @Test
    fun `should attach detected OCR entities as conservative candidate evidence`() {
        val text = textCleaner.cleanToDocumentText(
            """
                Faktura VAT
                Total 746,12 PLN
                IBAN PL61 1090 1014 0000 0712 1981 2874
            """.trimIndent()
        )
        val detectedEntities = listOf(
            OcrTextEntitySpan(OcrTextEntityType.AMOUNT, 18, 28),
            OcrTextEntitySpan(OcrTextEntityType.IBAN, 34, 63, OcrTextEntityScope.GLOBAL)
        )

        val result = extractor.extract(text, detectedEntities)

        assertEquals(detectedEntities, result.detectedEntities)
        assertTrue(
            "Invoice candidate should carry typed entity evidence without raw values",
            result.selected.evidence.any {
                it.evidenceType == EvidenceType.ENTITY &&
                    it.text == OcrTextEntityType.AMOUNT.name &&
                    it.documentType == DocumentType.INVOICE
            }
        )
    }

    @Test
    fun `should attach structural segments as conservative candidate evidence`() {
        val text = textCleaner.cleanToDocumentText(
            """
                Faktura VAT
                Pozycja Ilosc Kwota
                Papier 1 746,12 PLN
            """.trimIndent()
        ).copy(
            structuralSegments = listOf(
                segment(OcrTextStructuralSegmentType.TABLE_LIKE),
                segment(OcrTextStructuralSegmentType.PAYMENT)
            )
        )

        val result = extractor.extract(text, detectedEntities = emptyList())

        assertEquals(text.structuralSegments, result.structuralSegments)
        assertTrue(
            "Invoice candidate should carry typed structure evidence without raw values",
            result.selected.evidence.any {
                it.evidenceType == EvidenceType.STRUCTURE &&
                    it.text == OcrTextStructuralSegmentType.TABLE_LIKE.name &&
                    it.documentType == DocumentType.INVOICE
            }
        )
    }

    @Test
    fun `entity evidence should not promote generic document into bank or invoice`() {
        val text = textCleaner.cleanToDocumentText(
            """
                Informacja dla klienta
                Data: 2026-05-27
                Kwota zobowiazania 746,12 PLN
                Wplaty prosimy kierowac na rachunek bankowy nr: 19 14401101 40003 99026028695
            """.trimIndent()
        )
        val detectedEntities = entityReader.read(text).entities

        val result = extractor.extract(text, detectedEntities)

        assertEquals(DocumentType.OTHER, result.selected.type)
        assertTrue(result.detectedEntities.any { it.type == OcrTextEntityType.AMOUNT })
        assertTrue(result.detectedEntities.any { it.type == OcrTextEntityType.BANK_ACCOUNT })
        assertTrue(
            "Entity evidence may support alternates, but must not select BANK",
            result.selected.type != DocumentType.BANK
        )
        assertTrue(
            "Entity evidence may support alternates, but must not select INVOICE",
            result.selected.type != DocumentType.INVOICE
        )
    }

    @Test
    fun `structural segments should not promote generic document into invoice`() {
        val text = textCleaner.cleanToDocumentText(
            """
                Informacja dla klienta
                Tabela danych technicznych
                100 200 300
            """.trimIndent()
        ).copy(
            structuralSegments = listOf(
                segment(OcrTextStructuralSegmentType.TABLE_LIKE),
                segment(OcrTextStructuralSegmentType.PAYMENT)
            )
        )

        val result = extractor.extract(text)

        assertEquals(DocumentType.OTHER, result.selected.type)
        assertTrue(
            "Structure evidence may support existing candidates, but must not create invoice selection",
            result.selected.type != DocumentType.INVOICE
        )
    }

    @Test
    fun `payment entities should not override debt registry official letter candidate`() {
        val text = cleanFixture("pl_debt_registry_notice.txt")
        val detectedEntities = entityReader.read(text).entities

        val result = extractor.extract(text, detectedEntities)

        assertEquals(DocumentType.OFFICIAL_LETTER, result.selected.type)
        assertTrue(result.detectedEntities.any { it.type == OcrTextEntityType.AMOUNT })
        assertTrue(result.detectedEntities.any { it.type == OcrTextEntityType.BANK_ACCOUNT })
        assertTrue(
            "Debt registry context should keep bank as a non-selected alternate",
            result.candidates.any { it.type == DocumentType.BANK && !it.isSelected }
        )
        assertTrue(
            "Entity evidence should be visible for candidate analysis",
            result.candidates.any { candidate ->
                !candidate.isSelected &&
                    candidate.evidence.any { it.evidenceType == EvidenceType.ENTITY }
            }
        )
    }

    @Test
    fun `pro forma invoice-like document is blocked from high confidence invoice suggestion`() {
        val text = textCleaner.cleanToDocumentText(
            """
                Oferta pro forma
                Faktura VAT
                NIP: 1234567890
                Kwota: 1200,00 PLN
            """.trimIndent()
        )

        val result = extractor.extract(text)

        assertEquals(DocumentType.INVOICE, result.selected.type)
        assertTrue(
            "Pro forma context should attach a strong invoice conflict",
            result.selected.penalties.any { it.text == "pro_forma_or_offer" }
        )
    }

    @Test
    fun `receipt with tax id does not become invoice by conflict policy`() {
        val text = textCleaner.cleanToDocumentText(
            """
                Paragon fiskalny
                NIP: 1234567890
                Suma: 45,00 PLN
            """.trimIndent()
        )

        val result = extractor.extract(text)

        assertEquals(DocumentType.RECEIPT, result.selected.type)
        assertTrue(
            "Receipt with NIP should keep receipt evidence stronger than invoice",
            result.selected.score > (result.classification.secondBestScore)
        )
    }

    @Test
    fun `receipt with discount label and date does not become letter or issuer`() {
        val text = textCleaner.cleanToDocumentText(
            """
                RABAT
                PARAGON FISKALNY
                SprzedaĹĽ opodatkowana
                NIP 1234567890
                P.T.U. A 23%
                SUMA PLN 18,90
                KARTA 18,90
                2026-05-29
            """.trimIndent()
        )

        val result = extractor.extract(text)

        assertEquals(DocumentType.RECEIPT, result.selected.type)
        assertEquals(null, result.selected.entities.issuer)
        assertTrue(
            "Receipt should not expose Letter as selected or alternate winner",
            result.candidates.none { it.type == DocumentType.OFFICIAL_LETTER }
        )
    }

    @Test
    fun `bank alternate from iban only carries strong conflict`() {
        val text = textCleaner.cleanToDocumentText(
            """
                Informacja dla klienta
                IBAN PL61 1090 1014 0000 0712 1981 2874
            """.trimIndent()
        )

        val result = extractor.extract(text)

        val bankCandidate = result.candidates.firstOrNull { it.type == DocumentType.BANK }
        assertNotNull("IBAN should be retained only as an alternate bank signal", bankCandidate)
        assertTrue(
            "IBAN-only bank signal must be conflict-guarded",
            bankCandidate!!.penalties.any { it.text == "generic_bank_identifier_only" }
        )
    }

    private fun cleanFixture(name: String) =
        textCleaner.cleanToDocumentText(readFixture(name))

    private fun readFixture(name: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream("document_intelligence/$name")
        assertNotNull("Fixture not found: $name", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }

    private fun segment(type: OcrTextStructuralSegmentType): OcrTextStructuralSegment =
        OcrTextStructuralSegment(
            type = type,
            pageIndex = 0,
            startBlockIndex = 0,
            endBlockIndex = 0,
            startOffset = 0,
            endOffset = 10,
            confidence = 80,
            reason = "TEST"
        )
}
