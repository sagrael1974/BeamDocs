package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanPreviewViewModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewScreenState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanAutoApplyPolicy
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestionState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanSmartStateForSuggestionAvailability

/**
 * The review body: it owns the draft and hands every decision to a policy. The
 * screen above it owns the chrome, the overlays below it own their own state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanReviewContent(
    document: DocumentDetailUiModel,
    state: PostScanReviewScreenState,
    actions: PostScanReviewActions,
    sheets: PostScanReviewSheetStates,
    previewViewModel: PostScanPreviewViewModel,
    onDraftNameChanged: (name: String, wasExplicitlySelected: Boolean) -> Unit
) {
    val draft = rememberPostScanReviewDraftStates(document)
    val overlays = rememberPostScanReviewOverlayStates(document)
    val preview = rememberPostScanReviewPreview(
        document = document,
        isSaving = state.isSaving,
        previewViewModel = previewViewModel,
        onReady = actions.onReady
    )
    val smart = rememberPostScanReviewSmart(document, state.preSaveHeaderRecognition)
    val presentation = postScanReviewPresentation(
        document = document,
        smart = smart,
        folders = state.folders,
        selectedFolderId = draft.selectedFolderId,
        smartSuggestionState = draft.smartSuggestionState,
        smartSheetDecision = draft.smartSheetDecision,
        selectedDueDateIso = draft.selectedDueDateIso
    )

    LaunchedEffect(document.id, draft.name, draft.nameWasExplicitlySelected) {
        onDraftNameChanged(draft.name, draft.nameWasExplicitlySelected)
    }

    LaunchedEffect(state.createdFolderId) {
        val folderId = state.createdFolderId ?: return@LaunchedEffect
        draft.selectedFolderId = folderId
        overlays.showFolderPicker = false
        actions.onFolderCreatedConsumed()
    }

    LaunchedEffect(document.id, presentation.hasVisibleSmartSuggestion) {
        draft.smartSuggestionState = postScanSmartStateForSuggestionAvailability(
            current = draft.smartSuggestionState,
            hasVisibleSuggestion = presentation.hasVisibleSmartSuggestion
        )
    }

    PostScanSmartAutoApplyEffect(
        document = document,
        folders = state.folders,
        draft = draft,
        presentation = presentation
    )

    PostScanReviewForm(
        document = document,
        preview = preview,
        state = state,
        actions = actions,
        draft = draft,
        overlays = overlays,
        sheets = sheets,
        presentation = presentation
    )

    PostScanReviewOverlays(
        document = document,
        folders = state.folders,
        showDiscardDialog = state.showDiscardDialog,
        actions = actions,
        sheets = sheets,
        draft = draft,
        overlays = overlays,
        presentation = presentation
    )

    PostScanReviewPreviewOverlays(
        document = document,
        actions = actions,
        draft = draft,
        overlays = overlays,
        preview = preview
    )
}

/**
 * Slice 5 SS1-3 (decision A). Auto-apply writes only what the policy allows: the
 * name when analysis carries a recognized type + issuer + date/number (or a
 * learned title, principle 5), and the folder only when it matches an existing
 * one (never creates). Everything is compared to the stable baseline, so a late
 * OCR completion still applies as long as the user has not touched the field, and
 * a user edit or a sheet decision freezes it.
 */
@Composable
private fun PostScanSmartAutoApplyEffect(
    document: DocumentDetailUiModel,
    folders: List<FolderItem>,
    draft: PostScanReviewDraftStates,
    presentation: PostScanReviewPresentation
) {
    val suggestion = presentation.smart.suggestion
    LaunchedEffect(suggestion, folders, draft.smartSuggestionState) {
        if (draft.smartSuggestionState == PostScanSmartSuggestionState.Dismissed) {
            return@LaunchedEffect
        }
        if (draft.smartSheetDecision != PostScanSheetDecision.None) return@LaunchedEffect
        val suggestedName = suggestion.name
        if (
            !draft.smartNameAutoApplied &&
            suggestedName != null &&
            draft.name == document.displayName
        ) {
            val applyName = PostScanAutoApplyPolicy.postScanShouldAutoApplyName(
                suggestion = suggestion,
                autoApplyEnabled = PostScanAutoApplyPolicy.AUTO_APPLY_ENABLED,
                nameIsLearnedTitle = presentation.smart.nameIsLearnedTitle,
                isRecognizedType = document.analysisType != null,
                hasIssuer = document.analysisIssuer != null,
                hasDateOrNumber = document.analysisDate != null
            )
            if (applyName) {
                draft.name = suggestedName
                draft.smartNameAutoApplied = true
            }
        }
        if (
            !draft.smartFolderAutoApplied &&
            draft.selectedFolderId == document.folderId &&
            draft.smartSuggestionState != PostScanSmartSuggestionState.ExplicitNoFolder
        ) {
            presentation.autoSelectableFolderId?.let {
                draft.selectedFolderId = it
                draft.smartFolderAutoApplied = true
            }
        }
    }
}

/**
 * Binds the draft to the existing form column, including the save path: the
 * request itself is built by [postScanSaveRequest], so what the save carries is
 * decided outside Compose.
 */
@Composable
private fun PostScanReviewForm(
    document: DocumentDetailUiModel,
    preview: PostScanReviewPreview,
    state: PostScanReviewScreenState,
    actions: PostScanReviewActions,
    draft: PostScanReviewDraftStates,
    overlays: PostScanReviewOverlayStates,
    sheets: PostScanReviewSheetStates,
    presentation: PostScanReviewPresentation
) {
    val saveReview: (Boolean, Boolean) -> Unit = { requiresSignature, signNow ->
        if (!state.isSaving) {
            actions.onSave(
                postScanSaveRequest(
                    draftName = draft.name,
                    selectedFolderId = draft.selectedFolderId,
                    requiresSignature = requiresSignature,
                    signNow = signNow,
                    smart = presentation.smart,
                    presentation = presentation,
                    smartSuggestionState = draft.smartSuggestionState,
                    smartSheetDecision = draft.smartSheetDecision,
                    smartNameAutoApplied = draft.smartNameAutoApplied,
                    smartFolderAutoApplied = draft.smartFolderAutoApplied
                )
            )
        }
    }
    val openReminderForDueDate: () -> Unit = {
        sheets.openReminderSheet(
            presentation.visibleDueDateSuggestion?.dueDate,
            presentation.visibleDueDateSuggestion?.let {
                DocumentReminderSource.OCR_SUGGESTED
            } ?: DocumentReminderSource.MANUAL
        )
    }
    PostScanReviewFormColumn(
        state = PostScanReviewFormState(
            document = document,
            previewBitmap = preview.bitmap,
            isSaving = state.isSaving,
            isNameValid = draft.name.isNotBlank(),
            stripRole = presentation.stripRole,
            suggestion = presentation.smart.suggestion,
            smartNameAutoApplied = draft.smartNameAutoApplied,
            stripProposedFolderName = presentation.stripProposedFolderName,
            showOcrRecovery = overlays.showOcrRecovery,
            dueDateValue = presentation.dueDateValue,
            dueDateIsSuggested = presentation.dueDateIsSuggested
        ),
        actions = PostScanReviewFormActions(
            onOpenFullPreview = { overlays.showFullPreview = true },
            onOpenOcrTextViewer = { overlays.showOcrTextViewer = true },
            onOpenSmartSheet = { overlays.showSmartSuggestionSheet = true },
            onRetryOcr = actions.onRetryOcr,
            onContinueOcrManually = { overlays.showOcrRecovery = false },
            onShare = actions.onShare,
            onAddReminder = { sheets.openReminderSheet(null, DocumentReminderSource.MANUAL) },
            onSign = { saveReview(false, true) },
            onDueDateClick = openReminderForDueDate,
            onSave = { saveReview(false, false) },
            onDiscard = actions.onRequestDiscardConfirmation
        ),
        smartStripFocusRequester = overlays.smartStripFocusRequester
    )
}
