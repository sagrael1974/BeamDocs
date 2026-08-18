package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome

/** Where the review may send the user. The host owns every destination. */
data class PostScanReviewNavigation(
    val onNavigateBack: () -> Unit,
    val onNavigateToDocuments: () -> Unit,
    val onNavigateToPaywall: (source: String) -> Unit,
    val onNavigateToSignDocument: (documentId: Long) -> Unit
)

/** What the host wants to hear about while the review runs. */
data class PostScanReviewLifecycle(
    val onContentReady: () -> Unit = {},
    val onReady: () -> Unit = {},
    val onExitStarted: () -> Unit = {},
    val onExitCancelled: () -> Unit = {},
    val onFinished: (sourceType: String?) -> Unit = {}
)

/**
 * Everything one save carries. This was a nine-argument lambda repeated in three
 * signatures, which is also why the per-field outcomes were easy to reorder by
 * accident: they are positional there and named here.
 */
data class PostScanReviewSaveRequest(
    val name: String,
    val folderId: Long?,
    val requiresSignature: Boolean,
    val signNow: Boolean,
    val visibleSuggestedName: String?,
    val proposedFolderName: String?,
    val folderSuggestionName: String?,
    val nameOutcome: SmartOutcome,
    val folderOutcome: SmartOutcome
)

/** What the review can do. Every entry is served by the route. */
data class PostScanReviewActions(
    val onBack: () -> Unit,
    val onRetryOcr: () -> Unit,
    val onShare: () -> Unit,
    val onPrint: () -> Unit,
    val onDiscard: () -> Unit,
    val onSave: (PostScanReviewSaveRequest) -> Unit,
    val onCreateFolder: (name: String) -> Unit,
    val onFolderCreatedConsumed: () -> Unit,
    val onIgnoreSmartSuggestion: (proposedFolderName: String?, suggestedName: String?) -> Unit,
    val onAddReminder: (
        title: String,
        dueDate: String,
        reminderOption: DocumentReminderOption,
        source: DocumentReminderSource
    ) -> Unit,
    val onRequestDiscardConfirmation: () -> Unit,
    val onDismissDiscardConfirmation: () -> Unit,
    val onReady: () -> Unit
)

/** What the review renders. Held by the route, read by the screen and its content. */
data class PostScanReviewScreenState(
    val uiState: DocumentDetailUiState,
    val isSaving: Boolean,
    val folders: List<FolderItem>,
    val preSaveHeaderRecognition: PreSaveHeaderRecognitionUiState,
    val createdFolderId: Long?,
    val showDiscardDialog: Boolean
)

/**
 * Slice 3 outcome-driven save: the per-field outcomes drive the fingerprints and
 * the shadow events, so the request maps one to one onto the action instead of
 * being re-derived on the way out.
 */
internal fun PostScanReviewSaveRequest.toAction() = DocumentDetailAction.SavePostScanReview(
    name = name,
    folderId = folderId,
    requiresSignature = requiresSignature,
    signNow = signNow,
    folderSuggestionName = folderSuggestionName,
    proposedFolderName = proposedFolderName,
    visibleSuggestedName = visibleSuggestedName,
    nameOutcome = nameOutcome,
    folderOutcome = folderOutcome
)
