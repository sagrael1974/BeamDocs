package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentSearchMatcherTest {

    private fun createDummyDocument(
        displayName: String = "Document",
        suggestedName: String? = null,
        folderName: String? = null,
        extractedText: String? = null
    ): DocumentUiModel {
        return DocumentUiModel(
            id = 1L,
            fileName = "Document.pdf",
            displayName = displayName,
            formattedDate = "1. Jan 2026",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "uri",
            formattedSize = "1 KB",
            ocrStatus = OcrStatus.NONE,
            extractedText = extractedText,
            suggestedName = suggestedName,
            folderName = folderName
        )
    }

    @Test
    fun testNormalization_RemovesDiacritics() {
        val input = "Rachunęk Łódź Śląsk ĄĆĘŁŃÓŚŹŻ"
        val expected = "rachunek lodz slask acelnoszz"
        val actual = DocumentSearchMatcher.normalize(input)
        assertTrue("Expected '$expected', got '$actual'", actual == expected)
    }

    @Test
    fun testMatch_EmptyQuery_ReturnsTrue() {
        val doc = createDummyDocument()
        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc, "   ", isPro = false, translatedCategory = null))
    }

    @Test
    fun testMatch_DisplayName() {
        val doc = createDummyDocument(displayName = "Faktura za internet")
        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc, "faktura", false, null))
        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc, "Internet", false, null))
        assertFalse(DocumentSearchMatcher.matchesSearchQuery(doc, "telefon", false, null))
    }

    @Test
    fun testMatch_DiacriticsTolerant() {
        val doc = createDummyDocument(displayName = "Rachunęk")
        // User searches without diacritics
        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc, "Rachunek", false, null))
        // User searches with diacritics, document has none
        val doc2 = createDummyDocument(displayName = "Zazalenie")
        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc2, "Zażalenie", false, null))
    }

    @Test
    fun testMatch_TranslatedCategory() {
        val doc = createDummyDocument(displayName = "Doc")
        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc, "Steuer", false, "Steuern"))
        assertFalse(DocumentSearchMatcher.matchesSearchQuery(doc, "Rechnung", false, "Steuern"))
    }

    @Test
    fun testMatch_ProGating_OcrText() {
        val doc = createDummyDocument(displayName = "Doc", extractedText = "Sekretny tekst OCR")
        // Free user shouldn't match OCR text
        assertFalse(DocumentSearchMatcher.matchesSearchQuery(doc, "Sekretny", isPro = false, translatedCategory = null))
        // Pro user should match OCR text
        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc, "Sekretny", isPro = true, translatedCategory = null))
    }

    @Test
    fun testMatch_MultipleTokens() {
        val doc = createDummyDocument(
            displayName = "Faktura Orange",
            folderName = "Styczeń 2026"
        )
        // All tokens must match
        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc, "orange styczen", false, null))
        assertFalse(DocumentSearchMatcher.matchesSearchQuery(doc, "orange luty", false, null))
    }
}
