package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentTitleExtractorTest {
    private val cleaner = TextCleaner()
    private val extractor = DocumentTitleExtractor()

    @Test
    fun `extracts regulation titles from the document header for supported types`() {
        assertEquals(
            "Beforderungsbedingungen",
            extractor.extract(
                DocumentType.OFFICIAL_LETTER,
                cleaner.cleanToDocumentText("Deutsche Bahn\nBeforderungsbedingungen\nGultig ab 2026")
            )
        )
        assertEquals(
            "AGB",
            extractor.extract(
                DocumentType.CONTRACT,
                cleaner.cleanToDocumentText("Versicherer GmbH\nAGB\nVertrag")
            )
        )
    }

    @Test
    fun `does not treat regulation mentions in the body as document titles`() {
        val text = cleaner.cleanToDocumentText(
            "Stadtverwaltung\nBescheid\nAktenzeichen 123\nDatum 2026-05-14\nHinweise\n" +
                "Weitere Informationen\n" +
                "Es gelten die allgemeinen geschaftsbedingungen des Dienstleisters."
        )

        assertNull(extractor.extract(DocumentType.OFFICIAL_LETTER, text))
        assertNull(extractor.extract(DocumentType.INVOICE, text))
    }
}
