package com.rafaelpaula.beamdocs.documents.ui.list

sealed class DocumentsUiState {
    data object Loading : DocumentsUiState()
    data object Empty : DocumentsUiState()
    data class Success(val documents: List<DocumentUiModel>) : DocumentsUiState()
    data class Error(val message: String) : DocumentsUiState()
}
