package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestionState

/**
 * The whole review draft (Slice 5 §7): the two edited fields plus the three
 * decision flags.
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
    nameDecisionState: MutableState<PostScanSheetDecision>,
    folderDecisionState: MutableState<PostScanSheetDecision>,
    suggestionVisibilityState: MutableState<PostScanSmartSuggestionState>
) {
    var name by nameState
    var selectedFolderId by folderIdState
    var smartNameDecision by nameDecisionState
    var smartFolderDecision by folderDecisionState
    var smartSuggestionState by suggestionVisibilityState
}

/**
 * The keys are the ones each field carried before it moved into the holder: the
 * Draft fields and decisions survive recreation. A late document reload never
 * replaces the user's edits; a different document starts a fresh draft.
 */
@Composable
internal fun rememberPostScanReviewDraftStates(
    document: DocumentDetailUiModel
): PostScanReviewDraftStates = PostScanReviewDraftStates(
    nameState = rememberSaveable(document.id) {
        mutableStateOf(document.displayName)
    },
    folderIdState = rememberSaveable(document.id) {
        mutableStateOf(document.folderId)
    },
    nameDecisionState = rememberSaveable(document.id) { mutableStateOf(PostScanSheetDecision.None) },
    folderDecisionState = rememberSaveable(document.id) { mutableStateOf(PostScanSheetDecision.None) },
    suggestionVisibilityState = rememberSaveable(document.id) {
        mutableStateOf(PostScanSmartSuggestionState.None)
    }
)

/** Which overlay of the review is open. Visibility only - no decision lives here. */
@Stable
internal class PostScanReviewOverlayStates(
    folderPickerState: MutableState<Boolean>,
    createFolderDialogState: MutableState<Boolean>,
    smartSuggestionSheetState: MutableState<Boolean>,
    /**
     * Focus returns here when the Smart sheet closes, so TalkBack lands back on
     * the strip it was opened from, not at the top of the screen (SS9).
     */
    val smartStripFocusRequester: FocusRequester
) {
    var showFolderPicker by folderPickerState
    var showCreateFolderDialog by createFolderDialogState
    var showSmartSuggestionSheet by smartSuggestionSheetState

    val isAnyOpen: Boolean
        get() = showFolderPicker || showCreateFolderDialog || showSmartSuggestionSheet
}

/**
 * Same rule as the draft: each overlay keeps its original key. The folder
 * overlays survive a document reload, the Smart sheet closes when the reviewed
 * document changes.
 */
@Composable
internal fun rememberPostScanReviewOverlayStates(
    document: DocumentDetailUiModel
): PostScanReviewOverlayStates = PostScanReviewOverlayStates(
    folderPickerState = remember { mutableStateOf(false) },
    createFolderDialogState = remember { mutableStateOf(false) },
    smartSuggestionSheetState = remember(document.id) { mutableStateOf(false) },
    smartStripFocusRequester = remember(document.id) { FocusRequester() }
)
