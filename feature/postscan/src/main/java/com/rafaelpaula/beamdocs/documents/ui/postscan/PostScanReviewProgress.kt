package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * How far the review has got towards leaving the screen. Saving and leaving are
 * tracked apart because they end differently - a save may still hand off to
 * signing - but both block a second save or discard, which is what [isBusy]
 * guards.
 */
@Stable
internal class PostScanReviewProgress(
    savingState: MutableState<Boolean>,
    leavingState: MutableState<Boolean>,
    creatingFolderState: MutableState<Boolean>,
    createdFolderIdState: MutableState<Long?>,
    exitDiscardDialogState: MutableState<Boolean>
) {
    var isSaving by savingState
    var isLeaving by leavingState
    var isCreatingFolder by creatingFolderState
    var createdFolderId by createdFolderIdState
    var showExitDiscardDialog by exitDiscardDialogState

    /**
     * The folder result must be written to the review draft before save/discard
     * can continue. Otherwise a quick Save could commit the document without
     * the folder the user explicitly confirmed.
     */
    val isBusy: Boolean get() = isSaving || isLeaving || isCreatingFolder

    /** The review is over; the host decides where the user lands. */
    fun startLeaving() {
        isLeaving = true
    }

    fun cancelExit() {
        isSaving = false
        isLeaving = false
    }

    fun finishFolderCreation() {
        isCreatingFolder = false
    }
}

/**
 * The keys are the ones the fields carried while they were separate declarations
 * in the route: the save and leave flags follow the requested document, the exit
 * dialog follows the loaded one.
 */
@Composable
internal fun rememberPostScanReviewProgress(
    documentId: Long,
    reviewDocumentId: Long?
): PostScanReviewProgress = PostScanReviewProgress(
    savingState = remember(documentId) { mutableStateOf(false) },
    leavingState = remember(documentId) { mutableStateOf(false) },
    creatingFolderState = remember(documentId) { mutableStateOf(false) },
    createdFolderIdState = remember { mutableStateOf<Long?>(null) },
    exitDiscardDialogState = remember(reviewDocumentId) { mutableStateOf(false) }
)
