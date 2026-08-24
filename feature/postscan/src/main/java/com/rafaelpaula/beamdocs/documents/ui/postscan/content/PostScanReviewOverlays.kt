package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.AddReminderSheet
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfoActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanFolderOverlayActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPreviewOverlayActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetInput
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestionState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanDocumentInfoFolderPresentation
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanRejectSuggestionPatch
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.DiscardScanDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanDetailsSheet
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanFolderOverlays
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanPreviewOverlays
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanSmartSuggestionSheet

/**
 * Everything the review shows on top of the form: the folder overlays, the two
 * sheets, the discard dialog and the preview surfaces. None of them decides
 * anything on its own - each writes back into the draft it was handed.
 */
@Composable
internal fun PostScanReviewOverlays(
    document: DocumentDetailUiModel,
    folders: List<FolderItem>,
    showDiscardDialog: Boolean,
    actions: PostScanReviewActions,
    sheets: PostScanReviewSheetStates,
    draft: PostScanReviewDraftStates,
    overlays: PostScanReviewOverlayStates,
    presentation: PostScanReviewPresentation
) {
    PostScanFolderOverlays(
        showFolderPicker = overlays.showFolderPicker,
        showCreateFolderDialog = overlays.showCreateFolderDialog,
        folders = folders,
        selectedFolderId = draft.selectedFolderId,
        actions = PostScanFolderOverlayActions(
            onPickFolder = { folderId ->
                // Manual folder choice ends the Smart folder flow for this review:
                // the session state (Dismissed / ExplicitNoFolder) blocks folder
                // auto-apply, and the save-time outcome reflects the user's pick.
                draft.selectedFolderId = folderId
                draft.smartFolderAutoApplied = false
                draft.smartSuggestionState = if (folderId == null) {
                    PostScanSmartSuggestionState.ExplicitNoFolder
                } else {
                    PostScanSmartSuggestionState.Dismissed
                }
                overlays.showFolderPicker = false
            },
            onCreateFolderClick = {
                overlays.showFolderPicker = false
                overlays.showCreateFolderDialog = true
            },
            onDismissFolderPicker = { overlays.showFolderPicker = false },
            onCreateFolder = actions.onCreateFolder,
            onDismissCreateFolderDialog = { overlays.showCreateFolderDialog = false }
        )
    )

    PostScanReviewInfoSheets(
        document = document,
        actions = actions,
        sheets = sheets,
        draft = draft,
        overlays = overlays,
        presentation = presentation
    )

    PostScanReviewSmartSheet(
        document = document,
        folders = folders,
        actions = actions,
        draft = draft,
        overlays = overlays,
        presentation = presentation
    )

    if (showDiscardDialog) {
        DiscardScanDialog(
            sourceType = document.sourceType,
            onDismiss = actions.onDismissDiscardConfirmation,
            onConfirm = {
                actions.onDismissDiscardConfirmation()
                actions.onDiscard()
            }
        )
    }
}

/** The reminder sheet and the document info, both reachable from the overflow menu. */
@Composable
private fun PostScanReviewInfoSheets(
    document: DocumentDetailUiModel,
    actions: PostScanReviewActions,
    sheets: PostScanReviewSheetStates,
    draft: PostScanReviewDraftStates,
    overlays: PostScanReviewOverlayStates,
    presentation: PostScanReviewPresentation
) {
    if (sheets.showReminderSheet) {
        AddReminderSheet(
            defaultTitle = draft.name.ifBlank { document.displayName },
            initialDueDate = sheets.reminderPrefillDate,
            source = sheets.reminderSource,
            existingReminder = document.reminder,
            onDismiss = sheets::dismissReminderSheet,
            onDelete = { reminderId ->
                actions.onDeleteReminder(reminderId)
                draft.selectedDueDateIso = null
                sheets.dismissReminderSheet()
            },
            onSave = { reminderDraft ->
                actions.onSaveReminder(reminderDraft)
                draft.selectedDueDateIso = reminderDraft.dueDate
                sheets.dismissReminderSheet()
            }
        )
    }

    if (sheets.showDetailsSheet) {
        val folderPresentation = postScanDocumentInfoFolderPresentation(
            state = draft.smartSuggestionState,
            selectedFolderName = presentation.selectedFolder?.name,
            proposedFolderName = presentation.suggestedFolderName
        )
        PostScanDetailsSheet(
            info = PostScanDocumentInfo(
                name = draft.name,
                selectedFolderName = folderPresentation.selectedFolderName,
                proposedFolderName = folderPresentation.proposedFolderName,
                dueDateValue = presentation.dueDateValue,
                dueDateIsSuggested = presentation.dueDateIsSuggested
            ),
            actions = PostScanDocumentInfoActions(
                onNameChange = {
                    // Editing outside the sheet is picked up at save time: a
                    // corrected auto-applied name lands as CORRECTED, an untouched
                    // proposal as IGNORED_IMPLICIT (postScanFieldOutcome), so no
                    // flag is needed here. The baseline guard in the auto-apply
                    // effect keeps Smart from overwriting the edit.
                    draft.name = it
                    draft.nameWasExplicitlySelected = true
                },
                onFolderClick = {
                    sheets.showDetailsSheet = false
                    overlays.showFolderPicker = true
                },
                onDueDateClick = {
                    sheets.showDetailsSheet = false
                    sheets.openReminderSheet(
                        presentation.visibleDueDateSuggestion?.dueDate,
                        presentation.visibleDueDateSuggestion?.let {
                            DocumentReminderSource.OCR_SUGGESTED
                        } ?: DocumentReminderSource.MANUAL
                    )
                }
            ),
            onDismiss = { sheets.showDetailsSheet = false }
        )
    }
}

/** The Smart sheet: the one place where a suggestion is confirmed or rejected. */
@Composable
private fun PostScanReviewSmartSheet(
    document: DocumentDetailUiModel,
    folders: List<FolderItem>,
    actions: PostScanReviewActions,
    draft: PostScanReviewDraftStates,
    overlays: PostScanReviewOverlayStates,
    presentation: PostScanReviewPresentation
) {
    if (!overlays.showSmartSuggestionSheet) return
    val suggestion = presentation.smart.suggestion
    PostScanSmartSuggestionSheet(
        input = PostScanSmartSheetInput(
            suggestedName = suggestion.name,
            proposedFolderName = presentation.stripProposedFolderName,
            canCreateProposedFolder = presentation.smart.isProposedNewFolder,
            currentName = draft.name,
            selectedFolderId = draft.selectedFolderId,
            isAnalyzing = suggestion.isAnalyzing
        ),
        folders = folders,
        actions = PostScanSmartSheetActions(
            // Apply: keep or fix. Corrected when the user edited the name or
            // folder inside the sheet.
            onConfirm = { draftName, folderId, explicitNoFolder, createProposedFolder, corrected ->
                draft.name = draftName
                draft.nameWasExplicitlySelected = true
                draft.selectedFolderId = folderId
                draft.smartSheetDecision = if (corrected) {
                    PostScanSheetDecision.Corrected
                } else {
                    PostScanSheetDecision.Confirmed
                }
                if (explicitNoFolder) {
                    draft.smartSuggestionState = PostScanSmartSuggestionState.ExplicitNoFolder
                }
                if (createProposedFolder) {
                    presentation.stripProposedFolderName?.let(actions.onCreateFolder)
                }
                overlays.showSmartSuggestionSheet = false
                runCatching { overlays.smartStripFocusRequester.requestFocus() }
            },
            // Reject: revert the draft to baseline AND persist an ignored
            // fingerprint (both keys) so the suggestion does not return in Detail.
            // A permanent effect, distinct from cancel.
            onReject = {
                val patch = postScanRejectSuggestionPatch(
                    baselineName = document.displayName,
                    baselineFolderId = document.folderId
                )
                draft.name = patch.name
                draft.nameWasExplicitlySelected = true
                draft.selectedFolderId = patch.folderId
                draft.smartNameAutoApplied = false
                draft.smartFolderAutoApplied = false
                draft.smartSheetDecision = PostScanSheetDecision.Rejected
                draft.smartSuggestionState = PostScanSmartSuggestionState.Dismissed
                actions.onIgnoreSmartSuggestion(suggestion.folderName, suggestion.name)
                overlays.showSmartSuggestionSheet = false
                runCatching { overlays.smartStripFocusRequester.requestFocus() }
            },
            // Cancel / drag-to-dismiss: no decision, no effect on the outcome.
            onDismiss = {
                overlays.showSmartSuggestionSheet = false
                runCatching { overlays.smartStripFocusRequester.requestFocus() }
            }
        )
    )
}

/** The full-page preview and the recognized-text viewer. */
@Composable
internal fun PostScanReviewPreviewOverlays(
    document: DocumentDetailUiModel,
    actions: PostScanReviewActions,
    draft: PostScanReviewDraftStates,
    overlays: PostScanReviewOverlayStates,
    preview: PostScanReviewPreview
) {
    PostScanPreviewOverlays(
        document = document,
        title = draft.name.ifBlank { document.displayName },
        previewBitmap = preview.bitmap,
        isPreviewLoading = preview.isLoading,
        showFullPreview = overlays.showFullPreview,
        showOcrTextViewer = overlays.showOcrTextViewer,
        actions = PostScanPreviewOverlayActions(
            onDismissFullPreview = { overlays.showFullPreview = false },
            onDismissOcrTextViewer = { overlays.showOcrTextViewer = false },
            onShare = actions.onShare,
            onPrint = actions.onPrint,
            onRetryOcr = actions.onRetryOcr
        )
    )
}
