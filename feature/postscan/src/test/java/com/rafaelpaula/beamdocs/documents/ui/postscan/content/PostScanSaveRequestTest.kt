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
    fun `an untouched auto-applied name is accepted in silence`() {
        val request = saveRequest(
            draftName = "Invoice 2026",
            smartNameAutoApplied = true
        )

        assertEquals("Invoice 2026", request.name)
        assertEquals(SmartOutcome.AUTO_APPLIED_UNREVIEWED, request.nameOutcome)
        assertEquals("Invoice 2026", request.visibleSuggestedName)
    }

    @Test
    fun `an edited auto-applied name is corrected, not ignored`() {
        val request = saveRequest(
            draftName = "Rechnung Mai",
            smartNameAutoApplied = true
        )

        assertEquals(SmartOutcome.CORRECTED, request.nameOutcome)
    }

    @Test
    fun `a suggestion shown and left alone is silenced, never rejected`() {
        val request = saveRequest(
            draftName = "Scan 2026-07-30",
            smartNameAutoApplied = false
        )

        assertEquals(SmartOutcome.IGNORED_IMPLICIT, request.nameOutcome)
    }

    @Test
    fun `a name accepted from the strip is a confirmation, not silent acceptance`() {
        val request = saveRequest(
            draftName = "Invoice 2026",
            smartNameConfirmed = true
        )

        assertEquals(SmartOutcome.CONFIRMED, request.nameOutcome)
    }

    @Test
    fun `accepting the name from the strip decides nothing about the folder`() {
        val request = saveRequest(
            draftName = "Invoice 2026",
            smartNameConfirmed = true
        )

        assertEquals(SmartOutcome.IGNORED_IMPLICIT, request.folderOutcome)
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
            smartSheetDecision = PostScanSheetDecision.Rejected,
            smartSuggestionState = PostScanSmartSuggestionState.Dismissed
        )

        assertEquals(SmartOutcome.REJECTED, request.folderOutcome)
        assertEquals("Rechnungen", request.folderSuggestionName)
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

    @Test
    fun `signing keeps the same request shape as a plain save`() {
        val request = saveRequest(draftName = "Invoice 2026", signNow = true)

        assertEquals(true, request.signNow)
        assertEquals(false, request.requiresSignature)
    }

    private fun saveRequest(
        draftName: String,
        selectedFolderId: Long? = null,
        signNow: Boolean = false,
        suggestion: PostScanSmartSuggestion = suggestion(),
        smartSuggestionState: PostScanSmartSuggestionState = PostScanSmartSuggestionState.None,
        smartSheetDecision: PostScanSheetDecision = PostScanSheetDecision.None,
        smartNameAutoApplied: Boolean = false,
        smartNameConfirmed: Boolean = false,
        smartFolderAutoApplied: Boolean = false
    ) = postScanSaveRequest(
        draftName = draftName,
        selectedFolderId = selectedFolderId,
        requiresSignature = false,
        signNow = signNow,
        smart = PostScanReviewSmart(suggestion = suggestion, nameIsLearnedTitle = false),
        presentation = presentation(suggestion),
        smartSuggestionState = smartSuggestionState,
        smartSheetDecision = smartSheetDecision,
        smartNameAutoApplied = smartNameAutoApplied,
        smartNameConfirmed = smartNameConfirmed,
        smartFolderAutoApplied = smartFolderAutoApplied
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
        suggestedFolderName = suggestion.folderName,
        autoSelectableFolderId = null,
        stripRole = PostScanSmartStripRole.Smart,
        hasVisibleSmartSuggestion = suggestion.hasAnything,
        visibleDueDateSuggestion = null,
        dueDateValue = null,
        dueDateIsSuggested = false
    )
}
