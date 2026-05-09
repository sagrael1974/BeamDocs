package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.annotation.StringRes

sealed class DocumentsUiState {
    data object Loading : DocumentsUiState()
    data object Empty : DocumentsUiState()
    data class Success(
        val documents: List<DocumentUiModel>,
        val showProOcrHint: Boolean = false
    ) : DocumentsUiState()
    data class Error(@StringRes val messageRes: Int) : DocumentsUiState()
}
