package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.annotation.StringRes

sealed class DocumentDetailUiState {
    data object Loading : DocumentDetailUiState()
    data class Success(
        val document: DocumentDetailUiModel,
        val isCreatingA4Copy: Boolean = false,
        /**
         * Keeps a completed Smart review from briefly reappearing while the
         * document and its persisted decision memory refresh independently.
         */
        val isSmartSuggestionHandled: Boolean = false
    ) : DocumentDetailUiState()
    data object FileNotFound : DocumentDetailUiState()
    data class Error(val message: String) : DocumentDetailUiState()
}

sealed class DocumentDetailEvent {
    data object NavigateBack : DocumentDetailEvent()
    data class ShareDocument(val uiModel: DocumentDetailUiModel) : DocumentDetailEvent()
    data class OpenDocument(val uiModel: DocumentDetailUiModel) : DocumentDetailEvent()
    data class PrintDocument(val uiModel: DocumentDetailUiModel) : DocumentDetailEvent()
    data class NavigateToSignDocument(val documentId: Long) : DocumentDetailEvent()
    data class NavigateToPaywall(val source: String) : DocumentDetailEvent()
    data class ShowMessage(@StringRes val messageRes: Int) : DocumentDetailEvent()
    data class ShowError(@StringRes val messageRes: Int) : DocumentDetailEvent()
    data class FolderCreated(val folderId: Long) : DocumentDetailEvent()
    data class ReminderSaved(val notification: ReminderNotificationState?) : DocumentDetailEvent()
    data object SmartSuggestionApplied : DocumentDetailEvent()
    data object PostScanReviewSaved : DocumentDetailEvent()
    data object PostScanReviewDiscarded : DocumentDetailEvent()
}
