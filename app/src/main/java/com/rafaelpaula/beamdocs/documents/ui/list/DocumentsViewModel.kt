package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DocumentsViewModel @Inject constructor(
    private val repository: DocumentsRepository,
    private val errorTracker: ErrorTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow<DocumentsUiState>(DocumentsUiState.Loading)
    val uiState: StateFlow<DocumentsUiState> = _uiState.asStateFlow()

    init {
        observeDocuments()
    }

    private fun observeDocuments() {
        viewModelScope.launch {
            repository.getDocuments()
                .catch { e ->
                    errorTracker.logNonFatal(e, "documents_load_failed")
                    _uiState.value = DocumentsUiState.Error("Nie udało się załadować dokumentów.")
                }
                .collect { docs ->
                    _uiState.value = if (docs.isEmpty()) {
                        DocumentsUiState.Empty
                    } else {
                        // Mapping to UiModel happens here – date formatting stays out of UI
                        DocumentsUiState.Success(docs.map { it.toUiModel() })
                    }
                }
        }
    }

    fun onAction(action: DocumentsAction) {
        when (action) {
            is DocumentsAction.DeleteClick -> deleteDocument(action.id)
            is DocumentsAction.RetryClick -> retry()
            is DocumentsAction.ScanClick,
            is DocumentsAction.DocumentClick,
            is DocumentsAction.SettingsClick,
            is DocumentsAction.ShareClick -> Unit // handled by Route
        }
    }

    private val _events = kotlinx.coroutines.flow.MutableSharedFlow<DocumentsEvent>()
    val events = _events.asSharedFlow()

    private fun deleteDocument(id: Long) {
        viewModelScope.launch {
            try {
                repository.deleteDocument(id)
                _events.emit(DocumentsEvent.DocumentDeleted)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "delete_document_failed")
                _uiState.value = DocumentsUiState.Error("Nie udało się usunąć dokumentu.")
            }
        }
    }

    fun retry() {
        _uiState.value = DocumentsUiState.Loading
        observeDocuments()
    }
}

sealed class DocumentsEvent {
    object DocumentDeleted : DocumentsEvent()
}
