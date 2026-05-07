package com.rafaelpaula.beamdocs.documents.ui.detail

sealed class DocumentDetailUiState {
    data object Loading : DocumentDetailUiState()
    data class Success(val document: DocumentDetailUiModel) : DocumentDetailUiState()
    data object FileNotFound : DocumentDetailUiState()
    data class Error(val message: String) : DocumentDetailUiState()
}

sealed class DocumentDetailEvent {
    data object NavigateBack : DocumentDetailEvent()
    data class ShareDocument(val uiModel: DocumentDetailUiModel) : DocumentDetailEvent()
    data class OpenDocument(val uiModel: DocumentDetailUiModel) : DocumentDetailEvent()
    data class NavigateToSignDocument(val documentId: Long) : DocumentDetailEvent()
    data class NavigateToPaywall(val source: String) : DocumentDetailEvent()
    data class ShowError(val message: String) : DocumentDetailEvent()
    data object SmartSuggestionApplied : DocumentDetailEvent()
    data object PostScanReviewSaved : DocumentDetailEvent()
}
