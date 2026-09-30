package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderDecision
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderDecisionPolicy
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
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
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSaveRequest
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartReviewCard
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestion
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestionState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanAllowsProposedFolder
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanFieldOutcome
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPolicyAllowsStrip
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanSmartSuggestion

/**
 * What Smart proposes for this document, independent of the draft. Every field
 * is compared to `document.displayName`, never to what the user has typed - that
 * separation is the point of the type (F3).
 */
internal data class PostScanReviewSmart(
    val suggestion: PostScanSmartSuggestion,
    /**
     * A high-confidence staged-header category may back the category preference
     * when the user saves before full OCR has populated the document row.
     */
    val folderLearningCategory: String? = null,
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
    preSaveHeaderRecognition: PreSaveHeaderRecognitionUiState,
    folders: List<FolderItem>
): PostScanReviewSmart {
    val preSaveHeaderResult = preSaveHeaderRecognition.result?.takeIf { it.hasSuggestion }
    // Raw header name - the model compares to the stable baseline, never to the
    // live draft, so a `!= name` filter here would reintroduce F3.
    val preSaveHeaderCanAutoFill = preSaveHeaderRecognition.isHighConfidence
    val headerFolderDecision = remember(preSaveHeaderResult?.categoryKey, preSaveHeaderCanAutoFill, folders) {
        preSaveHeaderFolderDecision(preSaveHeaderResult?.categoryKey, preSaveHeaderCanAutoFill, folders)
    }
    val folderProposal = postScanFolderProposal(
        document = document,
        documentNewFolderName = document.proposedNewFolderCategoryKey?.let { categoryFolderName(it) },
        headerDecision = headerFolderDecision,
        headerNewFolderName = (headerFolderDecision as? FolderDecision.ProposedCategory)
            ?.let { categoryFolderName(it.categoryKey) }
    )
    val learnedTitleProposalRaw = document.learnedTitleProposal?.takeIf { it.isNotBlank() }
    val analysisSummary = AnalysisSummaryUi.rememberSummary(document)
    val suggestionGate = AnalysisSummaryUi.buildSuggestionGate(
        ocrStatus = document.ocrStatus,
        confidence = document.analysisConfidence,
        hasAnalysisSummary = analysisSummary != null,
        suggestedName = document.suggestedName,
        currentName = document.displayName,
        hasCategoryLabel = document.categoryLabel != null,
        isStandaloneTitle = document.isStandaloneTitleSuggestion
    )
    val suggestion = postScanSmartSuggestion(
        baselineName = document.displayName,
        suggestedName = document.suggestedName,
        analysisConfidence = document.analysisConfidence,
        learnedTitleProposal = learnedTitleProposalRaw,
        canAutoPrefillLearnedTitle = document.canAutoPrefillLearnedTitle,
        preSaveHeaderName = preSaveHeaderResult?.safeSuggestedName,
        preSaveHeaderIsHighConfidence = preSaveHeaderCanAutoFill,
        proposedFolderName = folderProposal?.name,
        maxFolderNameLength = MAX_FOLDER_NAME_LENGTH,
        ocrStatus = document.ocrStatus,
        preSaveHeaderRunning = preSaveHeaderRecognition.status ==
            PreSaveHeaderRecognitionStatus.RUNNING,
        namePrivacyState = AnalysisSummaryUi.buildNamePrivacyState(
            document = document,
            suggestionGate = suggestionGate,
            learnedTitleProposal = learnedTitleProposalRaw
        ),
        proposedFolderId = folderProposal?.existingFolderId,
        sourceType = document.sourceType
    )
    return PostScanReviewSmart(
        suggestion = suggestion,
        folderLearningCategory = preSaveHeaderFolderLearningCategory(
            categoryKey = preSaveHeaderResult?.categoryKey,
            isHighConfidence = preSaveHeaderCanAutoFill,
            ocrStatus = document.ocrStatus
        ),
        nameIsLearnedTitle = suggestion.name != null &&
            suggestion.name == document.learnedTitleProposal?.trim() &&
            document.canAutoPrefillLearnedTitle
    )
}

/** The folder the review proposes: an existing folder by ID, or a new folder by name. */
internal data class PostScanFolderProposal(val name: String, val existingFolderId: Long?)

/**
 * Full OCR's folder decision (Detail's loader) wins; the staged header fills in only when OCR
 * proposed nothing. Names are resolved by the caller, so this stays free of resources.
 */
internal fun postScanFolderProposal(
    document: DocumentDetailUiModel,
    documentNewFolderName: String?,
    headerDecision: FolderDecision,
    headerNewFolderName: String?
): PostScanFolderProposal? {
    document.preferredFolderName?.let { return PostScanFolderProposal(it, document.suggestedFolderId) }
    documentNewFolderName?.let { return PostScanFolderProposal(it, existingFolderId = null) }
    return when (headerDecision) {
        is FolderDecision.ExistingFolder ->
            PostScanFolderProposal(headerDecision.folder.name, headerDecision.folder.id)
        is FolderDecision.ProposedCategory ->
            headerNewFolderName?.let { PostScanFolderProposal(it, existingFolderId = null) }
        FolderDecision.Ambiguous, FolderDecision.None -> null
    }
}

/**
 * The staged header's folder goes through the same decision as Detail, so an alias folder in
 * another language is proposed as that folder and a tie proposes nothing. Only a high-confidence
 * header decides at all.
 */
internal fun preSaveHeaderFolderDecision(
    categoryKey: String?,
    isHighConfidence: Boolean,
    folders: List<FolderItem>
): FolderDecision = FolderDecisionPolicy.decide(
    categoryKey = categoryKey,
    confidence = FolderSuggestionConfidence.fromHighConfidence(isHighConfidence),
    folders = folders
)

/**
 * The staged header may fill the category-preference gap only before full OCR
 * resolves the document. Once OCR reaches a terminal state, its category is
 * authoritative and must not be replaced by a retained header result.
 */
internal fun preSaveHeaderFolderLearningCategory(
    categoryKey: String?,
    isHighConfidence: Boolean,
    ocrStatus: OcrStatus
): String? = categoryKey?.takeIf {
    isHighConfidence && (ocrStatus == OcrStatus.PENDING || ocrStatus == OcrStatus.PROCESSING)
}

/** How the draft and the suggestion together present the review right now. */
internal data class PostScanReviewPresentation(
    val smart: PostScanReviewSmart,
    val selectedFolder: FolderItem?,
    val suggestedFolderName: String?,
    /** Rule whose folder suggestion is currently rendered in this review. */
    val visibleFolderMemoryRuleId: String?,
    val stripRole: PostScanSmartStripRole,
    val hasVisibleSmartSuggestion: Boolean
) {
    /**
     * The proposal the Smart card shows. Built only from values this review may
     * already render: the folder is [suggestedFolderName], gated like everywhere
     * else, and a name kept private stays out of the card and its semantics.
     */
    val smartCard: PostScanSmartReviewCard
        get() = PostScanSmartReviewCard(
            suggestedName = smart.suggestion.name
                ?.takeUnless { smart.suggestion.namePrivacyKeptPrivate },
            suggestedFolderName = suggestedFolderName
        )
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
    smartNameDecision: PostScanSheetDecision,
    smartFolderDecision: PostScanSheetDecision = PostScanSheetDecision.None
): PostScanReviewPresentation {
    val suggestion = smart.suggestion
    // Slice 7: the same persisted-suggestion visibility gate as Detail, so a
    // suggestion the user already ignored/accepted (matching fingerprint) does not
    // reappear here.
    val smartUiDecision = SmartSuggestionUiPolicy.evaluate(
        SmartSuggestionUiInput(
            ocrDone = document.ocrStatus == OcrStatus.DONE,
            analysisConfidence = document.analysisConfidence,
            suggestedName = suggestion.name,
            currentName = document.displayName,
            proposedFolderName = suggestion.folderName,
            currentFolderId = selectedFolderId,
            category = document.category,
            isStandaloneTitle = document.isStandaloneTitleSuggestion,
            ignoredFingerprintKeys = document.ignoredSmartFingerprintKeys,
            acceptedFingerprintKeys = document.acceptedSmartFingerprintKeys
        )
    )
    val canShowFolderProposal = document.ocrStatus != OcrStatus.DONE ||
        smartUiDecision.folder.isVisible
    return PostScanReviewPresentation(
        smart = smart,
        selectedFolder = folders.firstOrNull { it.id == selectedFolderId },
        // A proposal stays visibly distinct from a selected folder. It opens the
        // existing review sheet and is never selected or created implicitly.
        suggestedFolderName = suggestion.folderName
            ?.takeIf { selectedFolderId == null }
            ?.takeIf { postScanAllowsProposedFolder(smartSuggestionState) }
            ?.takeIf { canShowFolderProposal },
        visibleFolderMemoryRuleId = document.preferredFolderMemoryRuleId
            ?.takeIf { suggestion.folderName != null }
            ?.takeIf { selectedFolderId == null }
            ?.takeIf { postScanAllowsProposedFolder(smartSuggestionState) }
            ?.takeIf { canShowFolderProposal },
        stripRole = postScanSmartStripRole(
            state = smartSuggestionState,
            sheetDecision = if (suggestion.allowsNameSuggestion) smartNameDecision else smartFolderDecision,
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
            suggestion.namePrivacyKeptPrivate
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
    smart: PostScanReviewSmart,
    presentation: PostScanReviewPresentation,
    smartSuggestionState: PostScanSmartSuggestionState,
    smartNameDecision: PostScanSheetDecision,
    smartFolderDecision: PostScanSheetDecision
): PostScanReviewSaveRequest {
    val suggestion = smart.suggestion
    val nameOutcome = postScanFieldOutcome(
        hadVisibleSuggestion = suggestion.name != null,
        autoApplied = false,
        sheetDecision = smartNameDecision,
        draftMatchesSuggestion = suggestion.name != null &&
            draftName.trim() == suggestion.name.trim()
    )
    val folderOutcome = postScanFieldOutcome(
        hadVisibleSuggestion = suggestion.folderName != null &&
            smartFolderDecision != PostScanSheetDecision.None,
        autoApplied = false,
        sheetDecision = smartFolderDecision,
        draftMatchesSuggestion = false
    )
    return PostScanReviewSaveRequest(
        name = draftName.trim(),
        folderId = selectedFolderId,
        requiresSignature = requiresSignature,
        folderLearningCategory = smart.folderLearningCategory,
        visibleFolderMemoryRuleId = presentation.visibleFolderMemoryRuleId,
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
