package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSaveRequest
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartReviewCard
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestion
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestionState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartTrust
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The review shows two kinds of value: what Save writes (the name field and the
 * Folder row) and what Smart proposes (the card below them). These pin that the
 * two never trade places.
 */
class PostScanReviewValuesTest {

    private val rechnungen = FolderItem(id = 3L, name = "Rechnungen", createdAt = 0L)

    @Test
    fun `an unresolved folder proposal stays in the card and is not saved`() {
        val review = review(selectedFolderId = null)

        assertNull(review.presentation.selectedFolder)
        assertNull(review.request.folderId)
        assertNull(review.request.proposedFolderName)
        assertEquals("Rechnungen", review.presentation.smartCard.suggestedFolderName)
    }

    @Test
    fun `the folder row names exactly the folder the save writes`() {
        val review = review(selectedFolderId = rechnungen.id)

        assertEquals(rechnungen.name, review.presentation.selectedFolder?.name)
        assertEquals(rechnungen.id, review.request.folderId)
        // Once a folder is chosen, there is no folder left to propose.
        assertNull(review.presentation.smartCard.suggestedFolderName)
    }

    @Test
    fun `a name only proposal shows only the name`() {
        val card = review(suggestion = suggestion(folderName = null)).presentation.smartCard

        assertEquals(PostScanSmartReviewCard("Rechnung Nordwind", null), card)
    }

    @Test
    fun `a folder only proposal shows only the folder`() {
        val card = review(suggestion = suggestion(name = null)).presentation.smartCard

        assertEquals(PostScanSmartReviewCard(null, "Rechnungen"), card)
    }

    @Test
    fun `a proposal of both shows both`() {
        val card = review().presentation.smartCard

        assertEquals(PostScanSmartReviewCard("Rechnung Nordwind", "Rechnungen"), card)
    }

    @Test
    fun `an explicit no folder choice drops the folder proposal and saves no folder`() {
        val review = review(smartSuggestionState = PostScanSmartSuggestionState.ExplicitNoFolder)

        assertNull(review.presentation.selectedFolder)
        assertNull(review.request.folderId)
        assertNull(review.presentation.smartCard.suggestedFolderName)
    }

    @Test
    fun `a typed name is saved while the proposal stays pending`() {
        val review = review(draftName = "Mein Name")

        assertEquals("Mein Name", review.request.name)
        assertEquals(SmartOutcome.DEFERRED, review.request.nameOutcome)
        assertEquals("Rechnung Nordwind", review.presentation.smartCard.suggestedName)
    }

    @Test
    fun `closing the sheet without a decision defers and creates no folder`() {
        val review = review(smartNameDecision = PostScanSheetDecision.None)

        assertEquals(PostScanSmartStripRole.Smart, review.presentation.stripRole)
        assertEquals(SmartOutcome.DEFERRED, review.request.nameOutcome)
        assertNull(review.request.proposedFolderName)
    }

    @Test
    fun `a name kept private never reaches the card`() {
        val card = review(
            suggestion = suggestion(folderName = null, keptPrivate = true)
        ).presentation.smartCard

        assertNull(card.suggestedName)
        assertFalse(card.hasValues)
    }

    @Test
    fun `analysis without a proposal keeps the generic message`() {
        val review = review(suggestion = suggestion(name = null, folderName = null, isAnalyzing = true))

        assertEquals(PostScanSmartStripRole.Smart, review.presentation.stripRole)
        assertFalse(review.presentation.smartCard.hasValues)
    }

    private class Review(
        val presentation: PostScanReviewPresentation,
        val request: PostScanReviewSaveRequest
    )

    private fun review(
        draftName: String = "Scan",
        selectedFolderId: Long? = null,
        suggestion: PostScanSmartSuggestion = suggestion(),
        smartSuggestionState: PostScanSmartSuggestionState = PostScanSmartSuggestionState.Suggested,
        smartNameDecision: PostScanSheetDecision = PostScanSheetDecision.None
    ): Review {
        val smart = PostScanReviewSmart(suggestion = suggestion, nameIsLearnedTitle = false)
        val presentation = postScanReviewPresentation(
            document = document(),
            smart = smart,
            folders = listOf(rechnungen),
            selectedFolderId = selectedFolderId,
            smartSuggestionState = smartSuggestionState,
            smartNameDecision = smartNameDecision
        )
        return Review(
            presentation = presentation,
            request = postScanSaveRequest(
                draftName = draftName,
                selectedFolderId = selectedFolderId,
                requiresSignature = false,
                smart = smart,
                presentation = presentation,
                smartSuggestionState = smartSuggestionState,
                smartNameDecision = smartNameDecision,
                smartFolderDecision = PostScanSheetDecision.None
            )
        )
    }

    private fun suggestion(
        name: String? = "Rechnung Nordwind",
        folderName: String? = "Rechnungen",
        keptPrivate: Boolean = false,
        isAnalyzing: Boolean = false
    ) = PostScanSmartSuggestion(
        name = name,
        folderName = folderName,
        trust = PostScanSmartTrust.MEDIUM,
        isAnalyzing = isAnalyzing,
        namePrivacyKeptPrivate = keptPrivate
    )

    private fun document() = DocumentDetailUiModel(
        id = 7L,
        fileName = "Scan.pdf",
        displayName = "Scan",
        formattedDate = "25 Sep 2026",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = OcrStatus.PENDING,
        extractedText = null
    )
}
