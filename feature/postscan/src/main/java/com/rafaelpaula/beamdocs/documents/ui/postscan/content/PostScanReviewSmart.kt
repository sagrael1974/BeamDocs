package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentDueDateCandidate
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.AnalysisSummaryUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiInput
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiPolicy
import com.rafaelpaula.beamdocs.documents.ui.contract.categoryFolderName
import com.rafaelpaula.beamdocs.documents.ui.contract.folderSuggestionName
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSaveRequest
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanAutoApplyPolicy
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestion
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestionState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanAllowsProposedFolder
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanFieldOutcome
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPolicyAllowsStrip
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanSmartSuggestion
import com.rafaelpaula.beamdocs.documents.ui.postscan.toDisplayDueDate

private const val VISIBLE_DUE_DATE_CONFIDENCE = 0.7f

/**
 * What Smart proposes for this document, independent of the draft. Every field
 * is compared to `document.displayName`, never to what the user has typed - that
 * separation is the point of the type (F3).
 */
internal data class PostScanReviewSmart(
    val suggestion: PostScanSmartSuggestion,
    val isProposedNewFolder: Boolean = false,
    /**
     * The learned title is the user's own prior decision (principle 5): highest
     * trust, and it bypasses both the auto-apply gate and the Slice 7 visibility
     * policy.
     */
    val nameIsLearnedTitle: Boolean
)

@Composable
internal fun rememberPostScanReviewSmart(
    document: DocumentDetailUiModel,
    preSaveHeaderRecognition: PreSaveHeaderRecognitionUiState
): PostScanReviewSmart {
    val proposedFolderName = document.preferredFolderName
        ?: document.proposedNewFolderCategoryKey?.let { categoryFolderName(it) }
    val preSaveHeaderResult = preSaveHeaderRecognition.result?.takeIf { it.hasSuggestion }
    // Raw header name - the model compares to the stable baseline, never to the
    // live draft, so a `!= name` filter here would reintroduce F3.
    val preSaveHeaderCanAutoFill = preSaveHeaderRecognition.isHighConfidence
    val preSaveHeaderFolderName = folderSuggestionName(
        FolderSuggestionPolicy.computeFolderSuggestion(
            categoryKey = preSaveHeaderResult?.categoryKey,
            confidence = FolderSuggestionConfidence.fromHighConfidence(preSaveHeaderCanAutoFill)
        )
    )
    val learnedTitleProposalRaw = document.learnedTitleProposal?.takeIf { it.isNotBlank() }
    val analysisSummary = AnalysisSummaryUi.rememberSummary(document)
    val suggestionGate = AnalysisSummaryUi.buildSuggestionGate(
        ocrStatus = document.ocrStatus,
        confidence = document.analysisConfidence,
        hasAnalysisSummary = analysisSummary != null,
        suggestedName = document.suggestedName,
        currentName = document.displayName,
        hasCategoryLabel = document.categoryLabel != null
    )
    val suggestion = postScanSmartSuggestion(
        baselineName = document.displayName,
        suggestedName = document.suggestedName,
        analysisConfidence = document.analysisConfidence,
        learnedTitleProposal = learnedTitleProposalRaw,
        canAutoPrefillLearnedTitle = document.canAutoPrefillLearnedTitle,
        preSaveHeaderName = preSaveHeaderResult?.safeSuggestedName,
        preSaveHeaderIsHighConfidence = preSaveHeaderCanAutoFill,
        proposedFolderName = proposedFolderName ?: preSaveHeaderFolderName,
        maxFolderNameLength = MAX_FOLDER_NAME_LENGTH,
        ocrStatus = document.ocrStatus,
        preSaveHeaderRunning = preSaveHeaderRecognition.status ==
            PreSaveHeaderRecognitionStatus.RUNNING,
        namePrivacyState = AnalysisSummaryUi.buildNamePrivacyState(
            document = document,
            suggestionGate = suggestionGate,
            learnedTitleProposal = learnedTitleProposalRaw
        )
    )
    return PostScanReviewSmart(
        suggestion = suggestion,
        isProposedNewFolder = document.proposedNewFolderCategoryKey != null,
        nameIsLearnedTitle = suggestion.name != null &&
            suggestion.name == document.learnedTitleProposal?.trim() &&
            document.canAutoPrefillLearnedTitle
    )
}

/** How the draft and the suggestion together present the review right now. */
internal data class PostScanReviewPresentation(
    val smart: PostScanReviewSmart,
    val selectedFolder: FolderItem?,
    val suggestedFolderName: String?,
    val autoSelectableFolderId: Long?,
    val stripRole: PostScanSmartStripRole,
    val hasVisibleSmartSuggestion: Boolean,
    val visibleDueDateSuggestion: DocumentDueDateCandidate?,
    val dueDateValue: String?,
    /** True only while the shown date is still the analysis suggestion, not a pick. */
    val dueDateIsSuggested: Boolean
) {
    /** The strip only ever offers a folder while none is picked. */
    val stripProposedFolderName: String?
        get() = suggestedFolderName.takeIf { selectedFolder == null }
}

/**
 * Pure presentation rules: everything the review derives from the document, the
 * folders and the current draft. Kept out of the composable so the Slice 7
 * visibility gate and the strip role can be tested without a UI.
 */
internal fun postScanReviewPresentation(
    document: DocumentDetailUiModel,
    smart: PostScanReviewSmart,
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    smartSuggestionState: PostScanSmartSuggestionState,
    smartSheetDecision: PostScanSheetDecision,
    selectedDueDateIso: String?
): PostScanReviewPresentation {
    val suggestion = smart.suggestion
    val visibleDueDateSuggestion = document.dueDateCandidate
        ?.takeIf { it.confidence >= VISIBLE_DUE_DATE_CONFIDENCE }
    // Slice 7: the same persisted-suggestion visibility gate as Detail, so a
    // suggestion the user already ignored/accepted (matching fingerprint) does not
    // reappear here.
    val smartUiDecision = SmartSuggestionUiPolicy.evaluate(
        SmartSuggestionUiInput(
            ocrDone = document.ocrStatus == OcrStatus.DONE,
            analysisConfidence = document.analysisConfidence,
            suggestedName = document.suggestedName,
            currentName = document.displayName,
            proposedFolderName = suggestion.folderName,
            currentFolderId = selectedFolderId,
            category = document.category,
            ignoredFingerprintKeys = document.ignoredSmartFingerprintKeys,
            acceptedFingerprintKeys = document.acceptedSmartFingerprintKeys
        )
    )
    return PostScanReviewPresentation(
        smart = smart,
        selectedFolder = folders.firstOrNull { it.id == selectedFolderId },
        suggestedFolderName = suggestion.folderName
            ?.takeIf { postScanAllowsProposedFolder(smartSuggestionState) },
        autoSelectableFolderId = PostScanAutoApplyPolicy
            .postScanAutoSelectableFolderId(suggestion, folders),
        // One strip, two presentation states, one destination (the Smart sheet).
        stripRole = postScanSmartStripRole(
            state = smartSuggestionState,
            sheetDecision = smartSheetDecision,
            policyAllowsStrip = postScanPolicyAllowsStrip(
                policyShouldShow = smartUiDecision.shouldShow,
                ocrDone = document.ocrStatus == OcrStatus.DONE,
                isAnalyzing = suggestion.isAnalyzing,
                keptPrivate = suggestion.namePrivacyKeptPrivate,
                nameIsLearnedTitle = smart.nameIsLearnedTitle
            ),
            hasSuggestionOrAnalyzing = suggestion.hasAnything ||
                suggestion.isAnalyzing ||
                suggestion.namePrivacyKeptPrivate
        ),
        hasVisibleSmartSuggestion = suggestion.hasAnything ||
            suggestion.namePrivacyKeptPrivate,
        visibleDueDateSuggestion = visibleDueDateSuggestion,
        // The persisted reminder sits between the draft echo and the analysis suggestion: the echo
        // shows an edit before the write lands, and the reminder keeps the row after a reload.
        dueDateValue = selectedDueDateIso?.toDisplayDueDate()
            ?: document.reminder?.formattedDueDate
            ?: visibleDueDateSuggestion?.dueDate?.toDisplayDueDate(),
        dueDateIsSuggested = selectedDueDateIso == null &&
            document.reminder == null &&
            visibleDueDateSuggestion != null
    )
}

/**
 * Turns the draft into the save request (Slice 3 §4). Pure, because the per-field
 * outcomes decide which fingerprints and shadow events the save writes, and that
 * is the part worth testing without a screen.
 */
internal fun postScanSaveRequest(
    draftName: String,
    selectedFolderId: Long?,
    requiresSignature: Boolean,
    signNow: Boolean,
    smart: PostScanReviewSmart,
    presentation: PostScanReviewPresentation,
    smartSuggestionState: PostScanSmartSuggestionState,
    smartSheetDecision: PostScanSheetDecision,
    smartNameAutoApplied: Boolean,
    smartNameConfirmed: Boolean,
    smartFolderAutoApplied: Boolean
): PostScanReviewSaveRequest {
    val suggestion = smart.suggestion
    // Accepting the name from the strip is a confirmation of the name and of
    // nothing else, so it is folded into the name's decision only. Folding it
    // into [smartSheetDecision] would teach the folder learner a choice the user
    // never made.
    val nameDecision = if (smartNameConfirmed) {
        PostScanSheetDecision.Confirmed
    } else {
        smartSheetDecision
    }
    val nameOutcome = postScanFieldOutcome(
        hadVisibleSuggestion = suggestion.name != null,
        autoApplied = smartNameAutoApplied,
        sheetDecision = nameDecision,
        draftMatchesSuggestion = suggestion.name != null &&
            draftName.trim() == suggestion.name.trim()
    )
    val folderOutcome = postScanFieldOutcome(
        hadVisibleSuggestion = suggestion.folderName != null,
        autoApplied = smartFolderAutoApplied,
        sheetDecision = smartSheetDecision,
        draftMatchesSuggestion = selectedFolderId != null &&
            selectedFolderId == presentation.autoSelectableFolderId
    )
    return PostScanReviewSaveRequest(
        name = draftName.trim(),
        folderId = selectedFolderId,
        requiresSignature = requiresSignature,
        signNow = signNow,
        visibleSuggestedName = suggestion.name,
        // Folder creation is an explicit Smart-sheet action. Saving must never
        // create a folder as a side effect.
        proposedFolderName = null,
        // The suggested folder name is the fingerprint key for the folder decision
        // (accepted or ignored); kept separate from the proposed name, which only
        // drives lazy creation.
        folderSuggestionName = suggestion.folderName
            ?.takeIf { folderOutcome != SmartOutcome.NONE },
        nameOutcome = nameOutcome,
        folderOutcome = folderOutcome
    )
}
