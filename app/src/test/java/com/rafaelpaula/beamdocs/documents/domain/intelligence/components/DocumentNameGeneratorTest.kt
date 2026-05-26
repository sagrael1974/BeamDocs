package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentNameGeneratorTest {

    private val generator = DocumentNameGenerator()

    @Test
    fun `should generate high confidence invoice name`() {
        val entities = DocumentEntities(
            issuer = "Apple",
            date = "2026-05-14",
            documentNumber = "FV-123"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.9f, 0f)
        
        val name = generator.generate(DocumentType.INVOICE, entities, confidence, 0L)
        assertEquals("Apple Invoice 2026-05-14 FV-123", name)
    }

    @Test
    fun `should fallback for low confidence`() {
        val entities = DocumentEntities(date = "2026-05-14")
        val confidence = ConfidenceBreakdown(0.1f, 0f, 0f, 0f, 0f, 0f)
        
        val name = generator.generate(DocumentType.OTHER, entities, confidence, 0L)
        assertEquals("Scan 2026-05-14", name)
    }

    @Test
    fun `should use official form title instead of generic document for medium confidence`() {
        val entities = DocumentEntities(
            documentTitle = "Pelnomocnictwo pocztowe",
            date = "2026-05-26"
        )
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence, 0L)

        assertEquals("Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should omit date from high confidence official form name`() {
        val entities = DocumentEntities(
            issuer = "Poczta Polska",
            documentTitle = "Pelnomocnictwo pocztowe",
            date = "2026-05-26"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.8f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence, 0L)

        assertEquals("Poczta Polska Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should remove trailing polish company suffix before appending type`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP",
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence, 0L)

        assertEquals("GRUPA PANDA MED HOLDING Medical 2026-05-14", name)
    }

    @Test
    fun `should remove complete polish company suffix before appending type`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP. Z O.O.",
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence, 0L)

        assertEquals("GRUPA PANDA MED HOLDING Medical 2026-05-14", name)
    }

    @Test
    fun `should not append generic reference to medical name`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP. Z O.O.",
            date = "2026-05-14",
            documentNumber = "umowyz"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.7f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence, 0L)

        assertEquals("GRUPA PANDA MED HOLDING Medical 2026-05-14", name)
    }

    @Test
    fun `should remove noisy polish company suffix with OCR zero`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP . z O 0.",
            date = "2026-06.14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence, 0L)

        assertEquals("GRUPA PANDA MED HOLDING Medical 2026-06-14", name)
    }

    @Test
    fun `should use bank document title when available`() {
        val entities = DocumentEntities(
            issuer = "BNP PARIBAS BANK POLSKA S.A.",
            documentTitle = "Dyspozycja wkladow na wypadek smierci",
            date = "2026-05-10"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence, 0L)

        assertEquals("BNP PARIBAS Dyspozycja wkladow na wypadek smierci 2026-05-10", name)
    }

    @Test
    fun `should normalize noisy ING issuer variants`() {
        val entities = DocumentEntities(
            issuer = "ING-DiRo AG 60628 Fronkfurt orn Main",
            date = "2023-11-06"
        )
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0.8f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence, 0L)

        assertEquals("ING Bank 2023-11-06", name)
    }

    @Test
    fun `should use FATCA CRS title for tax self certification names`() {
        val entities = DocumentEntities(
            issuer = "ING-DiBo AG",
            documentTitle = "FATCA CRS Self-certification",
            date = "2003-05-31",
            documentNumber = "GBFCFE403"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.8f, 0.3f, 0f)

        val name = generator.generate(DocumentType.TAX, entities, confidence, 0L)

        assertEquals("ING FATCA CRS Self-certification 2003-05-31", name)
    }

}
