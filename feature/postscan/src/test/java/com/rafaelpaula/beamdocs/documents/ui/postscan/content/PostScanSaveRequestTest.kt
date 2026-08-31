package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestion
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestionState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartTrust
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The save request is what the review actually persists, including the per-field
 * outcomes that drive the fingerprints. It used to be built inline in the
 * composable; these are the rules that survived the move.
 */
class PostScanSaveRequestTest {

    @Test
    fun `an accepted name is recorded as confirmed`() {
        val request = saveRequest(
            draftName = "Invoice 2026",
            smartNameDecision = PostScanSheetDecision.Confirmed
        )

        assertEquals("Invoice 2026", request.name)
        assertEquals(SmartOutcome.CONFIRMED, request.nameOutcome)
        assertEquals("Invoice 2026", request.visibleSuggestedName)
    }

    @Test
    fun `an edited name is recorded as corrected`() {
        val request = saveRequest(
            draftName = "Rechnung Mai",
            smartNameDecision = PostScanSheetDecision.Corrected
        )

        assertEquals(SmartOutcome.CORRECTED, request.nameOutcome)
    }

    @Test
    fun `a suggestion shown and left alone is silenced, never rejected`() {
        val request = saveRequest(
            draftName = "Scan 2026-07-30"
        )

        assertEquals(SmartOutcome.IGNORED_IMPLICIT, request.nameOutcome)
    }

    @Test
    fun `accepting a name leaves an unselected folder undecided`() {
        val request = saveRequest(
            draftName = "Invoice 2026",
            smartNameDecision = PostScanSheetDecision.Confirmed
        )

        assertEquals(SmartOutcome.CONFIRMED, request.nameOutcome)
        assertEquals(SmartOutcome.NONE, request.folderOutcome)
    }

    @Test
    fun `the draft name is trimmed on the way out`() {
        val request = saveRequest(draftName = "  Invoice 2026  ")

        assertEquals("Invoice 2026", request.name)
    }

    @Test
    fun `a rejected suggestion carries the folder fingerprint but creates no folder`() {
        val request = saveRequest(
            draftName = "Scan 2026-07-30",
            smartNameDecision = PostScanSheetDecision.Rejected,
            smartFolderDecision = PostScanSheetDecision.None,
            smartSuggestionState = PostScanSmartSuggestionState.Dismissed
        )

        assertEquals(SmartOutcome.NONE, request.folderOutcome)
        assertNull(request.folderSuggestionName)
        // Lazy folder creation is gated: a rejected suggestion must not resurrect
        // the folder at save time.
        assertNull(request.proposedFolderName)
    }

    @Test
    fun `a folder that was never suggested carries no fingerprint`() {
        val request = saveRequest(
            draftName = "Scan 2026-07-30",
            suggestion = suggestion(folderName = null)
        )

        assertEquals(SmartOutcome.NONE, request.folderOutcome)
        assertNull(request.folderSuggestionName)
    }

    private fun saveRequest(
        draftName: String,
        selectedFolderId: Long? = null,
        suggestion: PostScanSmartSuggestion = suggestion(),
        smartSuggestionState: PostScanSmartSuggestionState = PostScanSmartSuggestionState.None,
        smartNameDecision: PostScanSheetDecision = PostScanSheetDecision.None,
        smartFolderDecision: PostScanSheetDecision = PostScanSheetDecision.None
    ) = postScanSaveRequest(
        draftName = draftName,
        selectedFolderId = selectedFolderId,
        requiresSignature = false,
        smart = PostScanReviewSmart(suggestion = suggestion, nameIsLearnedTitle = false),
        presentation = presentation(suggestion),
        smartSuggestionState = smartSuggestionState,
        smartNameDecision = smartNameDecision,
        smartFolderDecision = smartFolderDecision
    )

    private fun suggestion(
        name: String? = "Invoice 2026",
        folderName: String? = "Rechnungen"
    ) = PostScanSmartSuggestion(
        name = name,
        folderName = folderName,
        trust = PostScanSmartTrust.HIGH,
        isAnalyzing = false,
        namePrivacyKeptPrivate = false
    )

    private fun presentation(suggestion: PostScanSmartSuggestion) = PostScanReviewPresentation(
        smart = PostScanReviewSmart(suggestion = suggestion, nameIsLearnedTitle = false),
        selectedFolder = null,
        suggestedFolderName = null,
        stripRole = PostScanSmartStripRole.Smart,
        hasVisibleSmartSuggestion = suggestion.hasAnything
    )
}
