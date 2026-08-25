package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestionState

/**
 * The whole review draft (Slice 5 §7): the two edited fields plus the three
 * decision flags and the due date the reminder sheet writes back.
 *
 * The holder keeps [MutableState] references rather than plain values, so every
 * field keeps the exact `remember` key it had while these were separate
 * declarations in the review body. Any new flag must map to a row in
 * `postScanFieldOutcome` (Slice 3 §4) or be pure telemetry.
 */
@Stable
internal class PostScanReviewDraftStates(
    nameState: MutableState<String>,
    folderIdState: MutableState<Long?>,
    nameAutoAppliedState: MutableState<Boolean>,
    nameConfirmedState: MutableState<Boolean>,
    folderAutoAppliedState: MutableState<Boolean>,
    sheetDecisionState: MutableState<PostScanSheetDecision>,
    suggestionVisibilityState: MutableState<PostScanSmartSuggestionState>,
    dueDateIsoState: MutableState<String?>
) {
    var name by nameState
    var selectedFolderId by folderIdState
    var smartNameAutoApplied by nameAutoAppliedState

    /**
     * The user applied the suggested name from the strip's own CTA. A name-only
     * counterpart to [smartSheetDecision]: a deliberate tap is a real
     * confirmation of the *name*, and must not be recorded as a decision about
     * the folder the user never touched.
     */
    var smartNameConfirmed by nameConfirmedState
    var smartFolderAutoApplied by folderAutoAppliedState
    var smartSheetDecision by sheetDecisionState
    var smartSuggestionState by suggestionVisibilityState
    var selectedDueDateIso by dueDateIsoState
}

/**
 * The keys are the ones each field carried before it moved into the holder: the
 * name and the folder re-seed when the persisted document changes them, every
 * decision flag resets only when the reviewed document itself changes.
 */
@Composable
internal fun rememberPostScanReviewDraftStates(
    document: DocumentDetailUiModel
): PostScanReviewDraftStates = PostScanReviewDraftStates(
    nameState = remember(document.id, document.displayName) {
        mutableStateOf(document.displayName)
    },
    folderIdState = remember(document.id, document.folderId) {
        mutableStateOf(document.folderId)
    },
    nameAutoAppliedState = remember(document.id) { mutableStateOf(false) },
    nameConfirmedState = remember(document.id) { mutableStateOf(false) },
    folderAutoAppliedState = remember(document.id) { mutableStateOf(false) },
    sheetDecisionState = remember(document.id) { mutableStateOf(PostScanSheetDecision.None) },
    suggestionVisibilityState = remember(document.id) {
        mutableStateOf(PostScanSmartSuggestionState.None)
    },
    dueDateIsoState = remember(document.id) { mutableStateOf<String?>(null) }
)

/** Which overlay of the review is open. Visibility only - no decision lives here. */
@Stable
internal class PostScanReviewOverlayStates(
    folderPickerState: MutableState<Boolean>,
    createFolderDialogState: MutableState<Boolean>,
    fullPreviewState: MutableState<Boolean>,
    ocrTextViewerState: MutableState<Boolean>,
    smartSuggestionSheetState: MutableState<Boolean>,
    ocrRecoveryState: MutableState<Boolean>,
    /**
     * Focus returns here when the Smart sheet closes, so TalkBack lands back on
     * the strip it was opened from, not at the top of the screen (SS9).
     */
    val smartStripFocusRequester: FocusRequester
) {
    var showFolderPicker by folderPickerState
    var showCreateFolderDialog by createFolderDialogState
    var showFullPreview by fullPreviewState
    var showOcrTextViewer by ocrTextViewerState
    var showSmartSuggestionSheet by smartSuggestionSheetState
    var showOcrRecovery by ocrRecoveryState
}

/**
 * Same rule as the draft: each overlay keeps its original key. The folder
 * overlays and the full preview survive a document reload, the text viewer and
 * the Smart sheet close when the reviewed document changes, and the OCR recovery
 * banner returns whenever the OCR status does.
 */
@Composable
internal fun rememberPostScanReviewOverlayStates(
    document: DocumentDetailUiModel
): PostScanReviewOverlayStates = PostScanReviewOverlayStates(
    folderPickerState = remember { mutableStateOf(false) },
    createFolderDialogState = remember { mutableStateOf(false) },
    fullPreviewState = remember { mutableStateOf(false) },
    ocrTextViewerState = remember(document.id) { mutableStateOf(false) },
    smartSuggestionSheetState = remember(document.id) { mutableStateOf(false) },
    ocrRecoveryState = remember(document.id, document.ocrStatus) { mutableStateOf(true) },
    smartStripFocusRequester = remember(document.id) { FocusRequester() }
)
