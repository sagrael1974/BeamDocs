package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTypeClassifierTest {

    private val cleaner = TextCleaner()
    private val classifier = DocumentTypeClassifier()

    @Test
    fun `should classify invoice correctly`() {
        val ocr = "Faktura VAT nr 123/2026\nSprzedawca: Firma Testowa\nNIP: 1234567890"
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)
        
        assertEquals(DocumentType.INVOICE, result.type)
        assertTrue(result.confidence > 0.5f)
    }

    @Test
    fun `should classify receipt correctly`() {
        val ocr = "PARAGON FISKALNY\nSUMA: 12.50 PLN\nBELEG NR 456"
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)
        
        assertEquals(DocumentType.RECEIPT, result.type)
        assertTrue(result.confidence > 0.5f)
    }

    @Test
    fun `should classify insurance correctly`() {
        val ocr = "AOK Nordwest\nVersicherungsschein\nPolisa ubezpieczeniowa"
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)
        
        assertEquals(DocumentType.INSURANCE, result.type)
        assertTrue(result.confidence > 0.5f)
    }
}
