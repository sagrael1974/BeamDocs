package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionFingerprint
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiInput
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiPolicy
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartNamePrivacyUiState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PostScanSmartPrefillTest {

    @Test
    fun `post scan smart review strip does not expose ignore on the main screen`() {
        val source = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/components/SmartReviewStrip.kt"
        )

        assertFalse(source.contains("R.string.smart_ignore"))
    }

    @Test
    fun `post scan review separates document info from smart suggestion sheet`() {
        // The screen owns the document info, the review body owns the Smart sheet
        // and the strip that opens it lives in the form column, so the wiring
        // spans four files.
        val screenContentSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "PostScanReviewScreenContent.kt"
        )
        val overlayStatesSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "content/PostScanReviewDraftStates.kt"
        )
        val contentSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "content/PostScanReviewContent.kt"
        )
        val formColumnSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "content/PostScanReviewFormColumn.kt"
        )

        assertTrue(overlayStatesSource.contains("var showSmartSuggestionSheet"))
        assertTrue(
            contentSource.contains("onOpenSmartSheet = { overlays.showSmartSuggestionSheet = true }")
        )
        assertTrue(screenContentSource.contains("onDocumentInfo = { sheets.showDetailsSheet = true }"))
        // The strip has exactly one destination, and it is the Smart sheet.
        assertTrue(formColumnSource.contains("onOpenSheet = actions.onOpenSmartSheet"))
        assertFalse(formColumnSource.contains("onDocumentInfo"))
    }

    @Test
    fun `post scan review propagates the live draft title into the scaffold`() {
        val contentSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "content/PostScanReviewContent.kt"
        )
        val screenContentSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "PostScanReviewScreenContent.kt"
        )

        assertTrue(contentSource.contains("onDraftNameChanged(draft.name)"))
        assertTrue(screenContentSource.contains("onDraftNameChanged = { name -> draftName = name }"))
        // The title is the name Save would write, never an unapplied suggestion.
        assertTrue(
            screenContentSource.contains("baselineName = document?.displayName")
        )
        assertFalse(screenContentSource.contains("preSaveHeaderSuggestedName ="))
    }

    @Test
    fun `the smart strip can apply the suggested name without opening the sheet`() {
        val formColumnSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "content/PostScanReviewFormColumn.kt"
        )
        val contentSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "content/PostScanReviewContent.kt"
        )

        assertTrue(formColumnSource.contains("onApplyName = actions.onApplySmartName"))
        assertTrue(contentSource.contains("draft.smartNameConfirmed = true"))
    }

    @Test
    fun `a late OCR result never moves the draft once saving has started`() {
        val contentSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "content/PostScanReviewContent.kt"
        )

        // Save snapshots the draft name at the tap; auto-apply must not move it
        // afterwards, or the title would show a name the save is not writing.
        assertTrue(contentSource.contains("if (isSaving) return@LaunchedEffect"))
        assertTrue(contentSource.contains("isSaving = state.isSaving"))
    }

    @Test
    fun `post scan smart sheet exposes name folder apply cancel and ignore controls`() {
        // The sheet now owns its own file, so the whole file is the sheet.
        val sheetSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "sheets/PostScanSmartSuggestionSheet.kt"
        )

        assertTrue(sheetSource.contains("R.string.smart_edit_title"))
        assertTrue(sheetSource.contains("R.string.smart_postscan_sheet_body"))
        assertTrue(sheetSource.contains("R.string.review_document_name_label"))
        assertTrue(sheetSource.contains("R.string.review_folder_label"))
        assertTrue(sheetSource.contains("R.string.no_folder"))
        // Three decisions: Übernehmen / Vorschlag ablehnen / Abbrechen.
        assertTrue(sheetSource.contains("R.string.smart_apply"))
        assertTrue(sheetSource.contains("R.string.smart_reject_suggestion"))
        assertTrue(sheetSource.contains("R.string.cancel"))
        assertFalse(sheetSource.contains("R.string.smart_ignore"))
        assertFalse(sheetSource.contains("R.string.smart_category"))
        assertFalse(sheetSource.contains("R.string.smart_detected_type_value"))
    }

    @Test
    fun `new visible suggestion moves empty post scan smart state to suggested`() {
        val state = postScanSmartStateForSuggestionAvailability(
            current = PostScanSmartSuggestionState.None,
            hasVisibleSuggestion = true
        )

        assertEquals(PostScanSmartSuggestionState.Suggested, state)
        assertTrue(postScanAllowsSmartStrip(state))
        assertTrue(postScanAllowsProposedFolder(state))
    }

    @Test
    fun `dismissed post scan smart state hides strip and proposed folder`() {
        val state = postScanSmartStateForSuggestionAvailability(
            current = PostScanSmartSuggestionState.Dismissed,
            hasVisibleSuggestion = true
        )

        assertEquals(PostScanSmartSuggestionState.Dismissed, state)
        assertFalse(postScanAllowsSmartStrip(state))
        assertFalse(postScanAllowsProposedFolder(state))
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = state,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `strip is Smart when there is a suggestion or analysis and no dismissal`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Suggested,
            sheetDecision = PostScanSheetDecision.None,
            policyAllowsStrip = true,
            hasSuggestionOrAnalyzing = true
        )

        assertEquals(PostScanSmartStripRole.Smart, role)
    }

    @Test
    fun `dismissed session state hides the strip`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Dismissed,
            sheetDecision = PostScanSheetDecision.None,
            policyAllowsStrip = true,
            hasSuggestionOrAnalyzing = true
        )

        assertEquals(PostScanSmartStripRole.Hidden, role)
    }

    @Test
    fun `rejecting the suggestion hides the strip immediately`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Suggested,
            sheetDecision = PostScanSheetDecision.Rejected,
            policyAllowsStrip = true,
            hasSuggestionOrAnalyzing = true
        )

        assertEquals(PostScanSmartStripRole.Hidden, role)
    }

    @Test
    fun `confirming or correcting the suggestion hides the strip immediately`() {
        listOf(PostScanSheetDecision.Confirmed, PostScanSheetDecision.Corrected).forEach {
            decision ->
            assertEquals(
                PostScanSmartStripRole.Hidden,
                postScanSmartStripRole(
                    state = PostScanSmartSuggestionState.Suggested,
                    sheetDecision = decision,
                    policyAllowsStrip = true,
                    hasSuggestionOrAnalyzing = true
                )
            )
        }
    }

    @Test
    fun `strip is Hidden with nothing to show and no analysis`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Suggested,
            sheetDecision = PostScanSheetDecision.None,
            policyAllowsStrip = true,
            hasSuggestionOrAnalyzing = false
        )

        assertEquals(PostScanSmartStripRole.Hidden, role)
    }

    @Test
    fun `Slice 7 policy gate hides the strip even with a suggestion present`() {
        // A full-OCR suggestion the shared policy has gated out (previously
        // ignored/accepted) must not reappear in PostScan.
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Suggested,
            sheetDecision = PostScanSheetDecision.None,
            policyAllowsStrip = false,
            hasSuggestionOrAnalyzing = true
        )

        assertEquals(PostScanSmartStripRole.Hidden, role)
    }

    @Test
    fun `Slice 7 ignored fingerprint hides the strip and an absent key shows it`() {
        val suggestedName = "Invoice 2026"
        val confidence = 0.9f
        val ignoredKey = SmartSuggestionFingerprint
            .forName(suggestedName, confidence).storageKey()

        fun allows(ignoredKeys: Set<String>): Boolean {
            val decision = SmartSuggestionUiPolicy.evaluate(
                SmartSuggestionUiInput(
                    ocrDone = true,
                    analysisConfidence = confidence,
                    suggestedName = suggestedName,
                    currentName = "Scan 2026-07-28",
                    proposedFolderName = null,
                    currentFolderId = null,
                    category = "invoice",
                    ignoredFingerprintKeys = ignoredKeys
                )
            )
            return postScanPolicyAllowsStrip(
                policyShouldShow = decision.shouldShow,
                ocrDone = true,
                isAnalyzing = false,
                keptPrivate = false,
                nameIsLearnedTitle = false
            )
        }

        // The same suggestion shows without a matching key, and hides once it has
        // been ignored — the DoD parity with Detail.
        assertTrue(allows(emptySet()))
        assertFalse(allows(setOf(ignoredKey)))
    }

    @Test
    fun `Slice 7 policy never hides the analysing or learned-title strip`() {
        // A gated policy result (false) is overridden by the bypass reasons.
        assertTrue(
            postScanPolicyAllowsStrip(
                policyShouldShow = false,
                ocrDone = false,
                isAnalyzing = true,
                keptPrivate = false,
                nameIsLearnedTitle = false
            )
        )
        assertTrue(
            postScanPolicyAllowsStrip(
                policyShouldShow = false,
                ocrDone = true,
                isAnalyzing = false,
                keptPrivate = false,
                nameIsLearnedTitle = true
            )
        )
    }

    @Test
    fun `reject patch reverts draft to baseline and dismisses`() {
        val patch = postScanRejectSuggestionPatch(
            baselineName = "Scan 2026-07-28",
            baselineFolderId = 3L
        )

        assertEquals("Scan 2026-07-28", patch.name)
        assertEquals(3L, patch.folderId)
        assertEquals(PostScanSmartSuggestionState.Dismissed, patch.smartState)
        assertFalse(patch.nameApplied)
        assertFalse(patch.nameAccepted)
        assertFalse(patch.folderApplied)
        assertEquals(null, patch.handledProposedFolderName)
    }

    @Test
    fun `explicit no folder keeps smart strip available but blocks proposed folder save`() {
        val state = postScanSmartStateForSuggestionAvailability(
            current = PostScanSmartSuggestionState.ExplicitNoFolder,
            hasVisibleSuggestion = true
        )

        assertEquals(PostScanSmartSuggestionState.ExplicitNoFolder, state)
        assertTrue(postScanAllowsSmartStrip(state))
        assertFalse(postScanAllowsProposedFolder(state))
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = state,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `document info hides proposed folder label after suggestion is dismissed`() {
        val presentation = postScanDocumentInfoFolderPresentation(
            state = PostScanSmartSuggestionState.Dismissed,
            selectedFolderName = null,
            proposedFolderName = "Invoices"
        )

        assertEquals(null, presentation.selectedFolderName)
        assertEquals(null, presentation.proposedFolderName)
        assertFalse(presentation.hasProposedFolder)
    }

    @Test
    fun `document info shows no proposed folder after explicit no-folder choice`() {
        val presentation = postScanDocumentInfoFolderPresentation(
            state = PostScanSmartSuggestionState.ExplicitNoFolder,
            selectedFolderName = null,
            proposedFolderName = "Invoices"
        )

        assertEquals(null, presentation.selectedFolderName)
        assertEquals(null, presentation.proposedFolderName)
        assertFalse(presentation.hasProposedFolder)
    }

    @Test
    fun `document info prefers manually selected folder over smart proposal`() {
        val presentation = postScanDocumentInfoFolderPresentation(
            state = PostScanSmartSuggestionState.Suggested,
            selectedFolderName = "Receipts",
            proposedFolderName = "Invoices"
        )

        assertEquals("Receipts", presentation.selectedFolderName)
        assertEquals(null, presentation.proposedFolderName)
        assertFalse(presentation.hasProposedFolder)
    }

    @Test
    fun `suggested state saves proposed folder only when no real folder is selected`() {
        assertEquals(
            "Invoices",
            postScanSaveProposedFolderName(
                state = PostScanSmartSuggestionState.Suggested,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = PostScanSmartSuggestionState.Suggested,
                selectedFolderId = 8L,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `post scan smart sheet confirm does not call final save action`() {
        // The sheet now owns its own file, so the whole file is the sheet.
        val sheetSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "sheets/PostScanSmartSuggestionSheet.kt"
        )

        // The sheet delegates via onConfirm/onReject; it never triggers the final
        // save action itself (that stays on the bottom bar).
        assertTrue(sheetSource.contains("onConfirm("))
        assertFalse(sheetSource.contains("SavePostScanReview"))
    }

    @Test
    fun `post scan smart sheet reject is separate from cancel`() {
        // The sheet now owns its own file, so the whole file is the sheet.
        val sheetSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "sheets/PostScanSmartSuggestionSheet.kt"
        )

        assertTrue(sheetSource.contains("onReject: () -> Unit"))
        assertTrue(sheetSource.contains("onClick = onReject"))
        assertTrue(sheetSource.contains("onClick = onDismiss"))
    }

    @Test
    fun `post scan smart reject persists through detail smart suggestion action`() {
        val source = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt"
        )
        val overlaysSource = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/" +
                "content/PostScanReviewOverlays.kt"
        )

        // Rejecting reverts the draft AND ignores the suggestion (both keys) so it
        // does not return in Detail.
        assertTrue(source.contains("DocumentDetailAction.IgnoreSmartSuggestion("))
        assertTrue(source.contains("suggestedName = suggestedName"))
        // The raw suggested folder name, not the one the visibility gate filtered.
        assertTrue(
            overlaysSource.contains(
                "actions.onIgnoreSmartSuggestion(suggestion.folderName, suggestion.name)"
            )
        )
        assertTrue(
            overlaysSource.contains(
                "draft.smartSuggestionState = PostScanSmartSuggestionState.Dismissed"
            )
        )
    }

    // --- Slice 4: draft-independent suggestion model -----------------------

    @Test
    fun `suggestion is derived from baseline and never sees the draft`() {
        // The function has no draft parameter at all, so a draft equal to the
        // suggestion cannot make it vanish (F3). Baseline differs -> suggestion.
        val suggestion = smartSuggestion(
            baselineName = "Scan 2026-07-30",
            suggestedName = "Invoice 2026"
        )

        assertEquals("Invoice 2026", suggestion.name)
        assertEquals(PostScanSmartTrust.HIGH, suggestion.trust)
        assertTrue(suggestion.hasAnything)
    }

    @Test
    fun `name disappears when it equals the document display name`() {
        val suggestion = smartSuggestion(
            baselineName = "Invoice 2026",
            suggestedName = "Invoice 2026"
        )

        assertEquals(null, suggestion.name)
        assertEquals(PostScanSmartTrust.NONE, suggestion.trust)
        assertFalse(suggestion.hasAnything)
    }

    @Test
    fun `folder is dropped above the max folder name length`() {
        val tooLong = "x".repeat(33)
        val suggestion = smartSuggestion(
            baselineName = "Scan",
            proposedFolderName = tooLong,
            maxFolderNameLength = 32
        )

        assertEquals(null, suggestion.folderName)
    }

    @Test
    fun `kept private name does not degrade trust to none`() {
        val suggestion = smartSuggestion(
            baselineName = "Scan",
            suggestedName = null,
            namePrivacyState = SmartNamePrivacyUiState.KeptPrivate
        )

        assertEquals(null, suggestion.name)
        assertTrue(suggestion.namePrivacyKeptPrivate)
        assertNotEquals(PostScanSmartTrust.NONE, suggestion.trust)
    }

    @Test
    fun `learned title outranks a fresh suggestion and is high trust`() {
        val suggestion = smartSuggestion(
            baselineName = "Scan",
            suggestedName = "Model Guess",
            analysisConfidence = 0.4f, // would be MEDIUM on its own
            learnedTitleProposal = "User Learned Title",
            canAutoPrefillLearnedTitle = true
        )

        assertEquals("User Learned Title", suggestion.name)
        assertEquals(PostScanSmartTrust.HIGH, suggestion.trust)
    }

    @Test
    fun `learned title is ignored when it is not auto-fillable`() {
        val suggestion = smartSuggestion(
            baselineName = "Scan",
            suggestedName = "Model Guess",
            analysisConfidence = 0.91f,
            learnedTitleProposal = "User Learned Title",
            canAutoPrefillLearnedTitle = false
        )

        assertEquals("Model Guess", suggestion.name)
    }

    @Test
    fun `full ocr suggestion band follows recognition thresholds`() {
        assertEquals(
            PostScanSmartTrust.HIGH,
            smartSuggestion(baselineName = "Scan", suggestedName = "X", analysisConfidence = 0.91f).trust
        )
        assertEquals(
            PostScanSmartTrust.MEDIUM,
            smartSuggestion(baselineName = "Scan", suggestedName = "X", analysisConfidence = 0.5f).trust
        )
    }

    @Test
    fun `pre-save header trust follows its high confidence flag`() {
        assertEquals(
            PostScanSmartTrust.HIGH,
            smartSuggestion(
                baselineName = "Scan",
                suggestedName = null,
                preSaveHeaderName = "Header Name",
                preSaveHeaderIsHighConfidence = true
            ).trust
        )
        assertEquals(
            PostScanSmartTrust.MEDIUM,
            smartSuggestion(
                baselineName = "Scan",
                suggestedName = null,
                preSaveHeaderName = "Header Name",
                preSaveHeaderIsHighConfidence = false
            ).trust
        )
    }

    @Test
    fun `folder-only suggestion is medium trust`() {
        val suggestion = smartSuggestion(
            baselineName = "Scan",
            suggestedName = null,
            proposedFolderName = "Invoices"
        )

        assertEquals(null, suggestion.name)
        assertEquals("Invoices", suggestion.folderName)
        assertEquals(PostScanSmartTrust.MEDIUM, suggestion.trust)
    }

    @Test
    fun `is analyzing reflects in-flight ocr and header work only`() {
        assertTrue(
            smartSuggestion(baselineName = "Scan", ocrStatus = OcrStatus.PROCESSING).isAnalyzing
        )
        assertTrue(
            smartSuggestion(baselineName = "Scan", ocrStatus = OcrStatus.PENDING).isAnalyzing
        )
        assertTrue(
            smartSuggestion(baselineName = "Scan", preSaveHeaderRunning = true).isAnalyzing
        )
        assertFalse(
            smartSuggestion(baselineName = "Scan", ocrStatus = OcrStatus.DONE).isAnalyzing
        )
    }

    // --- Slice 3: field outcome transition table ---------------------------

    @Test
    fun `no visible suggestion is NONE`() {
        assertEquals(
            SmartOutcome.NONE,
            postScanFieldOutcome(
                hadVisibleSuggestion = false,
                autoApplied = true,
                sheetDecision = PostScanSheetDecision.Confirmed,
                draftMatchesSuggestion = true
            )
        )
    }

    @Test
    fun `auto-applied and still matching with no sheet decision is unreviewed`() {
        assertEquals(
            SmartOutcome.AUTO_APPLIED_UNREVIEWED,
            outcome(autoApplied = true, sheetDecision = PostScanSheetDecision.None, draftMatches = true)
        )
    }

    @Test
    fun `auto-applied then edited outside the sheet is corrected`() {
        assertEquals(
            SmartOutcome.CORRECTED,
            outcome(autoApplied = true, sheetDecision = PostScanSheetDecision.None, draftMatches = false)
        )
    }

    @Test
    fun `not auto-applied but draft matches is unreviewed`() {
        assertEquals(
            SmartOutcome.AUTO_APPLIED_UNREVIEWED,
            outcome(autoApplied = false, sheetDecision = PostScanSheetDecision.None, draftMatches = true)
        )
    }

    @Test
    fun `shown, not used, no decision is implicit ignore`() {
        assertEquals(
            SmartOutcome.IGNORED_IMPLICIT,
            outcome(autoApplied = false, sheetDecision = PostScanSheetDecision.None, draftMatches = false)
        )
    }

    @Test
    fun `sheet decisions override auto-apply and draft state`() {
        // These three ignore autoApplied/draftMatches entirely.
        for (autoApplied in listOf(true, false)) {
            for (draftMatches in listOf(true, false)) {
                assertEquals(
                    SmartOutcome.CONFIRMED,
                    outcome(autoApplied, PostScanSheetDecision.Confirmed, draftMatches)
                )
                assertEquals(
                    SmartOutcome.CORRECTED,
                    outcome(autoApplied, PostScanSheetDecision.Corrected, draftMatches)
                )
                assertEquals(
                    SmartOutcome.REJECTED,
                    outcome(autoApplied, PostScanSheetDecision.Rejected, draftMatches)
                )
            }
        }
    }

    private fun outcome(
        autoApplied: Boolean,
        sheetDecision: PostScanSheetDecision,
        draftMatches: Boolean
    ): SmartOutcome = postScanFieldOutcome(
        hadVisibleSuggestion = true,
        autoApplied = autoApplied,
        sheetDecision = sheetDecision,
        draftMatchesSuggestion = draftMatches
    )

    private fun smartSuggestion(
        baselineName: String,
        suggestedName: String? = null,
        analysisConfidence: Float? = 0.91f,
        learnedTitleProposal: String? = null,
        canAutoPrefillLearnedTitle: Boolean = false,
        preSaveHeaderName: String? = null,
        preSaveHeaderIsHighConfidence: Boolean = false,
        proposedFolderName: String? = null,
        maxFolderNameLength: Int = 32,
        ocrStatus: OcrStatus = OcrStatus.DONE,
        preSaveHeaderRunning: Boolean = false,
        namePrivacyState: SmartNamePrivacyUiState? = null
    ): PostScanSmartSuggestion = postScanSmartSuggestion(
        baselineName = baselineName,
        suggestedName = suggestedName,
        analysisConfidence = analysisConfidence,
        learnedTitleProposal = learnedTitleProposal,
        canAutoPrefillLearnedTitle = canAutoPrefillLearnedTitle,
        preSaveHeaderName = preSaveHeaderName,
        preSaveHeaderIsHighConfidence = preSaveHeaderIsHighConfidence,
        proposedFolderName = proposedFolderName,
        maxFolderNameLength = maxFolderNameLength,
        ocrStatus = ocrStatus,
        preSaveHeaderRunning = preSaveHeaderRunning,
        namePrivacyState = namePrivacyState
    )

    private fun source(relativePath: String): String =
        repositoryRoot.resolve(relativePath.replace("/", File.separator)).readText()

    companion object {
        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }
    }
}
