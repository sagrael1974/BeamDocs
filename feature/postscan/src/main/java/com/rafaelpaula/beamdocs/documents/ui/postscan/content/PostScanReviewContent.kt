package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanPreviewViewModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewScreenState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanDocumentInfoFolderPresentation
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
    previewViewModel: PostScanPreviewViewModel,
    onActionsHeightChanged: (Dp) -> Unit
) {
    val draft = rememberPostScanReviewDraftStates(document)
    val overlays = rememberPostScanReviewOverlayStates(document)
    val preview = rememberPostScanReviewPreview(
        document = document,
        isSaving = state.isSaving,
        initialPage = state.initialPreviewPage,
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
        smartNameDecision = draft.smartNameDecision
    )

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

    PostScanReviewForm(
        document = document,
        preview = preview,
        state = state,
        actions = actions,
        draft = draft,
        overlays = overlays,
        presentation = presentation,
        onActionsHeightChanged = onActionsHeightChanged
    )

    PostScanReviewOverlays(
        document = document,
        folders = state.folders,
        showDiscardDialog = state.showDiscardDialog,
        actions = actions,
        draft = draft,
        overlays = overlays,
        presentation = presentation
    )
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
    presentation: PostScanReviewPresentation,
    onActionsHeightChanged: (Dp) -> Unit
) {
    val saveReview: (Boolean) -> Unit = { requiresSignature ->
        if (!state.isSaving) {
            actions.onSave(
                postScanSaveRequest(
                    draftName = draft.name,
                    selectedFolderId = draft.selectedFolderId,
                    requiresSignature = requiresSignature,
                    smart = presentation.smart,
                    presentation = presentation,
                    smartSuggestionState = draft.smartSuggestionState,
                    smartNameDecision = draft.smartNameDecision,
                    smartFolderDecision = draft.smartFolderDecision
                )
            )
        }
    }
    val folderPresentation = postScanDocumentInfoFolderPresentation(
        state = draft.smartSuggestionState,
        selectedFolderName = presentation.selectedFolder?.name,
        proposedFolderName = presentation.suggestedFolderName
    )
    PostScanReviewFormColumn(
        state = PostScanReviewFormState(
            document = document,
            preview = preview,
            isSaving = state.isSaving,
            isNameValid = draft.name.isNotBlank(),
            stripRole = presentation.stripRole,
            info = PostScanDocumentInfo(
                name = draft.name,
                selectedFolderName = folderPresentation.selectedFolderName,
                proposedFolderName = folderPresentation.proposedFolderName
            ),
            isOverlayOpen = overlays.isAnyOpen || state.showDiscardDialog
        ),
        actions = PostScanReviewFormActions(
            onOpenSmartSheet = { overlays.showSmartSuggestionSheet = true },
            onNameChange = { draft.name = it },
            onFolderClick = { overlays.showFolderPicker = true },
            onSave = { saveReview(false) },
            onDiscard = actions.onRequestDiscardConfirmation,
            onActionsHeightChanged = onActionsHeightChanged
        ),
        smartStripFocusRequester = overlays.smartStripFocusRequester
    )
}
