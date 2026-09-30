package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartNamePrivacyUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.*
import org.junit.Assert.*
import org.junit.Test

class PostScanImportNamingTest {
    @Test
    fun `all three name sources are unavailable on import while folders remain reviewable`() {
        listOf("learned", "full", "header").forEach { source ->
            val suggestion = suggestion(SOURCE_TYPE_IMPORT, source)
            assertNull(suggestion.name)
            assertFalse(suggestion.allowsNameSuggestion)
            assertFalse(suggestion.namePrivacyKeptPrivate)
            assertEquals("Rechnungen", suggestion.folderName)
            assertEquals(8L, suggestion.folderId)
            assertEquals(PostScanSmartTrust.MEDIUM, suggestion.trust)
            val sheet = sheet(suggestion)
            assertEquals("original-uuid.pdf", sheet.initialName)
            assertEquals(PostScanSmartSheetNameResult("original-uuid.pdf", PostScanSheetDecision.None),
                sheet.nameResult("Unseen OCR name"))
        }
    }

    @Test
    fun `scan still chooses each of the existing name sources`() {
        listOf("learned", "full", "header").forEach { source ->
            val suggestion = suggestion(SOURCE_TYPE_SCAN, source)
            assertEquals("Smart name", suggestion.name)
            assertTrue(suggestion.allowsNameSuggestion)
            assertEquals("Smart name", sheet(suggestion).initialName)
        }
    }

    @Test
    fun `applying the imported folder preserves an edited file name and carries no name outcome`() {
        val suggestion = suggestion(SOURCE_TYPE_IMPORT, "learned")
        val smart = PostScanReviewSmart(suggestion, nameIsLearnedTitle = false)
        val document = DocumentDetailUiModel(id = 7L, fileName = "original-uuid.pdf", displayName = "original-uuid.pdf",
            pageCount = 1, formattedDate = "", thumbnailUri = null, fileUri = "", extractedText = null, sourceType = SOURCE_TYPE_IMPORT, ocrStatus = OcrStatus.DONE,
            suggestedName = "Smart name", analysisConfidence = 0.95f)
        val presentation = postScanReviewPresentation(document, smart, emptyList(), null,
            PostScanSmartSuggestionState.Suggested, PostScanSheetDecision.None)
        assertNull(presentation.smartCard.suggestedName)
        assertEquals("Rechnungen", presentation.smartCard.suggestedFolderName)
        val request = postScanSaveRequest("My edited name", 8L, false, smart, presentation,
            PostScanSmartSuggestionState.Suggested, PostScanSheetDecision.Confirmed,
            PostScanSheetDecision.Confirmed)
        assertEquals("My edited name", request.name)
        assertEquals(8L, request.folderId)
        assertNull(request.visibleSuggestedName)
        assertEquals(SmartOutcome.NONE, request.nameOutcome)
        assertEquals(SmartOutcome.CONFIRMED, request.folderOutcome)
        assertNull(request.proposedFolderName)
    }

    @Test
    fun `folder-only import review ends after Apply even while full OCR is pending`() {
        val suggestion = suggestion(SOURCE_TYPE_IMPORT, "header").copy(isAnalyzing = true)
        val document = DocumentDetailUiModel(id = 7L, fileName = "original.pdf", displayName = "original",
            formattedDate = "", pageCount = 1, thumbnailUri = null, fileUri = "", extractedText = null,
            ocrStatus = OcrStatus.PENDING, sourceType = SOURCE_TYPE_IMPORT)
        listOf(PostScanSheetDecision.Confirmed, PostScanSheetDecision.Corrected).forEach { decision ->
            val presentation = postScanReviewPresentation(document,
                PostScanReviewSmart(suggestion, nameIsLearnedTitle = false), emptyList(), 8L,
                PostScanSmartSuggestionState.Suggested, PostScanSheetDecision.None, decision)
            assertEquals(PostScanSmartStripRole.Hidden, presentation.stripRole)
        }
        val noFolder = postScanReviewPresentation(document,
            PostScanReviewSmart(suggestion, nameIsLearnedTitle = false), emptyList(), null,
            PostScanSmartSuggestionState.ExplicitNoFolder, PostScanSheetDecision.None,
            PostScanSheetDecision.Corrected)
        assertEquals(PostScanSmartStripRole.Hidden, noFolder.stripRole)
    }

    @Test
    fun `a suppressed import name alone cannot keep the Smart card visible`() {
        val suggestion = suggestion(SOURCE_TYPE_IMPORT, "full").copy(folderName = null, folderId = null)
        val document = DocumentDetailUiModel(id = 7L, fileName = "original-uuid.pdf", displayName = "original-uuid.pdf", pageCount = 1, formattedDate = "", thumbnailUri = null, fileUri = "", extractedText = null,
            sourceType = SOURCE_TYPE_IMPORT, ocrStatus = OcrStatus.DONE,
            suggestedName = "Smart name", analysisConfidence = 0.95f)
        val presentation = postScanReviewPresentation(document,
            PostScanReviewSmart(suggestion, nameIsLearnedTitle = false), emptyList(), null,
            PostScanSmartSuggestionState.None, PostScanSheetDecision.None)
        assertFalse(presentation.hasVisibleSmartSuggestion)
        assertEquals(PostScanSmartStripRole.Hidden, presentation.stripRole)
    }

    private fun sheet(suggestion: PostScanSmartSuggestion) = PostScanSmartSheetInput(
        suggestion.name, suggestion.folderName, "original-uuid.pdf", null, false, false,
        suggestion.folderId, suggestion.allowsNameSuggestion)

    private fun suggestion(sourceType: String, source: String) = postScanSmartSuggestion(
        baselineName = "original-uuid.pdf", suggestedName = "Smart name".takeIf { source == "full" },
        analysisConfidence = 0.95f, learnedTitleProposal = "Smart name".takeIf { source == "learned" },
        canAutoPrefillLearnedTitle = true, preSaveHeaderName = "Smart name".takeIf { source == "header" },
        preSaveHeaderIsHighConfidence = true, proposedFolderName = "Rechnungen", maxFolderNameLength = 80,
        ocrStatus = OcrStatus.DONE, preSaveHeaderRunning = false,
        namePrivacyState = SmartNamePrivacyUiState.KeptPrivate, proposedFolderId = 8L, sourceType = sourceType)
}
