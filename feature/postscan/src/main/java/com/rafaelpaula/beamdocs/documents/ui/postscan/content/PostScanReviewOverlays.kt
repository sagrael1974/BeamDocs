package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanFolderOverlayActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetInput
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestionState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.nextSmartState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanSmartStateAfterFolderPick
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.DiscardScanDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanFolderOverlays
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanSmartSuggestionSheet

/**
 * Everything the review shows on top of the form: the folder overlays, the
 * Smart sheet and the discard dialog. None of them decides
 * anything on its own - each writes back into the draft it was handed.
 */
@Composable
internal fun PostScanReviewOverlays(
    document: DocumentDetailUiModel,
    folders: List<FolderItem>,
    showDiscardDialog: Boolean,
    actions: PostScanReviewActions,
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
                // Folder choice and Smart name review are independent. In
                // particular, the normal picker must not dismiss a pending name
                // banner before the user has accepted or rejected that name.
                draft.selectedFolderId = folderId
                draft.smartSuggestionState = postScanSmartStateAfterFolderPick(
                    current = draft.smartSuggestionState,
                    folderId = folderId,
                    hasFolderProposal = presentation.smart.suggestion.folderName != null
                )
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
            proposedFolderName = suggestion.folderName,
            currentName = draft.name,
            selectedFolderId = draft.selectedFolderId,
            explicitNoFolder = draft.smartSuggestionState == PostScanSmartSuggestionState.ExplicitNoFolder,
            isAnalyzing = suggestion.isAnalyzing,
            proposedFolderId = suggestion.folderId,
            allowsNameSuggestion = suggestion.allowsNameSuggestion
        ),
        folders = folders,
        actions = PostScanSmartSheetActions(
            // Apply: keep or fix. Corrected when the user edited the name or
            // folder inside the sheet.
            onConfirm = { draftName, nameDecision, folder ->
                draft.name = draftName
                draft.selectedFolderId = folder.folderId
                draft.smartNameDecision = nameDecision
                draft.smartFolderDecision = folder.decision
                draft.smartSuggestionState = folder.nextSmartState(draft.smartSuggestionState)
                // The created folder arrives through createdFolderId and is
                // selected there.
                folder.folderToCreate?.let(actions.onCreateFolder)
                overlays.showSmartSuggestionSheet = false
                runCatching { overlays.smartStripFocusRequester.requestFocus() }
            },
            // Reject: revert the draft to baseline AND persist an ignored
            // fingerprint (both keys) so the suggestion does not return in Detail.
            // A permanent effect, distinct from cancel.
            onReject = {
                if (suggestion.allowsNameSuggestion) {
                    draft.name = document.displayName
                    draft.smartNameDecision = PostScanSheetDecision.Rejected
                    actions.onIgnoreSmartSuggestion(null, suggestion.name, true)
                } else {
                    draft.smartFolderDecision = PostScanSheetDecision.Rejected
                    actions.onIgnoreSmartSuggestion(suggestion.folderName, null, false)
                }
                draft.smartSuggestionState = PostScanSmartSuggestionState.Dismissed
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
