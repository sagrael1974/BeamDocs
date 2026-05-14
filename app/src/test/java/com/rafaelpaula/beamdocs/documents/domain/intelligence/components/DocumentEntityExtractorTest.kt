package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentEntityExtractorTest {

    private val cleaner = TextCleaner()
    private val extractor = DocumentEntityExtractor()

    @Test
    fun `should extract invoice entities correctly`() {
        val ocr = "Faktura VAT nr FV/123/2026\nData: 14.05.2026\nSprzedawca: Apple Inc.\nTotal: 999.00 EUR"
        val text = cleaner.clean(ocr)
        val entities = extractor.extract(text, DocumentType.INVOICE)
        
        assertEquals("Apple Inc.", entities.issuer)
        assertEquals("2026-05-14", entities.date)
        assertEquals("FV/123/2026", entities.documentNumber)
        assertEquals("999.00", entities.amount)
    }

    @Test
    fun `should extract issuer with correct casing`() {
        val ocr = "AOK Nordwest\nVersicherung\nUbezpieczenia"
        val text = cleaner.clean(ocr)
        val entities = extractor.extract(text, DocumentType.INSURANCE)
        
        assertEquals("AOK Nordwest", entities.issuer)
    }
}
