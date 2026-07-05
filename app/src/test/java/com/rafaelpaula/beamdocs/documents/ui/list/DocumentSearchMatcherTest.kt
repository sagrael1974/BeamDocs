package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentSearchMatcherTest {

    private fun createDummyDocument(
        displayName: String = "Document",
        suggestedName: String? = null,
        folderName: String? = null,
        extractedText: String? = null,
        nameSource: DocumentNameSource = DocumentNameSource.USER,
        ocrStatus: OcrStatus = OcrStatus.NONE,
        analysisConfidence: Float? = null,
        namingFinalPrivacyBand: PrivacySafetyBand? = null
    ): DocumentUiModel {
        val listTitle = DocumentListTitlePolicy.resolveTitle(
            displayName = displayName,
            suggestedName = suggestedName,
            nameSource = nameSource,
            ocrStatus = ocrStatus,
            analysisConfidence = analysisConfidence,
            namingFinalPrivacyBand = namingFinalPrivacyBand
        )
        return DocumentUiModel(
            id = 1L,
            fileName = "Document.pdf",
            displayName = displayName,
            listTitle = listTitle,
            formattedDate = "1. Jan 2026",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "uri",
            formattedSize = "1 KB",
            ocrStatus = ocrStatus,
            extractedText = extractedText,
            suggestedName = suggestedName,
            folderName = folderName,
            nameSource = nameSource,
            analysisConfidence = analysisConfidence,
            namingFinalPrivacyBand = namingFinalPrivacyBand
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
    fun testMatch_FreeAndPro_OcrText() {
        val doc = createDummyDocument(displayName = "Doc", extractedText = "Sekretny tekst OCR")

        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc, "Sekretny", isPro = false, translatedCategory = null))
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

    @Test
    fun testMatch_UserAndSmartApplied_DoNotMatchHiddenSuggestedName() {
        listOf(DocumentNameSource.USER, DocumentNameSource.SMART_APPLIED).forEach { source ->
            val doc = createDummyDocument(
                displayName = "Scan 2026",
                suggestedName = "Faktura Orange",
                nameSource = source,
                ocrStatus = OcrStatus.DONE,
                analysisConfidence = 0.9f,
                namingFinalPrivacyBand = PrivacySafetyBand.HIGH
            )

            assertFalse(DocumentSearchMatcher.matchesSearchQuery(doc, "Orange", false, null))
        }
    }

    @Test
    fun testMatch_GeneratedSafeTitle_MatchesListTitle() {
        val doc = createDummyDocument(
            displayName = "Scan 2026",
            suggestedName = "Faktura Orange",
            nameSource = DocumentNameSource.GENERATED,
            ocrStatus = OcrStatus.DONE,
            analysisConfidence = 0.9f,
            namingFinalPrivacyBand = PrivacySafetyBand.HIGH
        )

        assertTrue(DocumentSearchMatcher.matchesSearchQuery(doc, "Orange", false, null))
    }

    @Test
    fun testMatch_GeneratedUnsafeSuggestion_DoesNotMatchSuggestedName() {
        listOf(
            Triple(0.69f, PrivacySafetyBand.HIGH, OcrStatus.DONE),
            Triple(0.9f, PrivacySafetyBand.MEDIUM, OcrStatus.DONE),
            Triple(0.9f, PrivacySafetyBand.HIGH, OcrStatus.PROCESSING)
        ).forEach { (confidence, privacyBand, ocrStatus) ->
            val doc = createDummyDocument(
                displayName = "Scan 2026",
                suggestedName = "Faktura Orange",
                nameSource = DocumentNameSource.GENERATED,
                ocrStatus = ocrStatus,
                analysisConfidence = confidence,
                namingFinalPrivacyBand = privacyBand
            )

            assertFalse(DocumentSearchMatcher.matchesSearchQuery(doc, "Orange", false, null))
        }
    }
}
