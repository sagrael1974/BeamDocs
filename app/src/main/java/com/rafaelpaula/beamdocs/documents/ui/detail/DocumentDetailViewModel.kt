package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.rafaelpaula.beamdocs.documents.data.worker.OcrWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import java.io.File
import javax.inject.Inject

@HiltViewModel
class DocumentDetailViewModel @Inject constructor(
    private val repository: DocumentsRepository,
    private val workManager: WorkManager,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow<DocumentDetailUiState>(DocumentDetailUiState.Loading)
    val uiState: StateFlow<DocumentDetailUiState> = _uiState.asStateFlow()

    private val _events = Channel<DocumentDetailEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var flowId: String = ""

    fun loadDocument(id: Long) {
        flowId = "doc_$id"
        viewModelScope.launch {
            val doc = repository.getDocument(id)
            if (doc == null) {
                _uiState.value = DocumentDetailUiState.FileNotFound
                return@launch
            }
            _uiState.value = if (File(doc.fileUri).exists()) {
                DocumentDetailUiState.Success(doc.toDetailUiModel())
            } else {
                DocumentDetailUiState.FileNotFound
            }
        }
    }

    fun onAction(action: DocumentDetailAction) {
        when (action) {
            is DocumentDetailAction.BackClick ->
                _events.trySend(DocumentDetailEvent.NavigateBack)

            is DocumentDetailAction.ShareClick -> {
                val doc = currentDoc() ?: return
                analytics.trackShareClicked(flowId, "detail")
                _events.trySend(DocumentDetailEvent.ShareDocument(doc))
            }

            is DocumentDetailAction.OpenPdfClick -> {
                val doc = currentDoc() ?: return
                _events.trySend(DocumentDetailEvent.OpenDocument(doc))
            }

            is DocumentDetailAction.RenameConfirm ->
                renameDocument(action.newName)

            is DocumentDetailAction.DeleteClick ->
                deleteDocument()

            is DocumentDetailAction.DeleteOrphanClick ->
                deleteDocument()

            is DocumentDetailAction.RetryOcr ->
                retryOcr()

            is DocumentDetailAction.ApplySuggestedName ->
                renameDocument(action.name)
        }
    }

    fun onShareCompleted() = analytics.trackShareCompleted(flowId)

    fun onShareFailed(errorType: String) {
        analytics.trackShareFailed(flowId, errorType)
        errorTracker.logNonFatal(Exception("Share failed: $errorType"), "share_failed")
        _events.trySend(DocumentDetailEvent.ShowError("Nie znaleziono aplikacji do udostępnienia pliku."))
    }

    private fun renameDocument(newName: String) {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            try {
                repository.renameDocument(doc.id, newName)
                loadDocument(doc.id)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "rename_document_failed")
                _events.send(DocumentDetailEvent.ShowError("Nie udało się zmienić nazwy."))
            }
        }
    }

    private fun deleteDocument() {
        val doc = currentDoc() ?: run {
            // FileNotFound state – delete orphan by id stored in flowId
            viewModelScope.launch {
                val id = flowId.removePrefix("doc_").toLongOrNull() ?: return@launch
                runCatching { repository.deleteDocument(id) }
                _events.send(DocumentDetailEvent.NavigateBack)
            }
            return
        }
        viewModelScope.launch {
            try {
                repository.deleteDocument(doc.id)
                _events.send(DocumentDetailEvent.NavigateBack)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "delete_document_failed")
                _events.send(DocumentDetailEvent.ShowError("Nie udało się usunąć dokumentu."))
            }
        }
    }

    private fun retryOcr() {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            repository.updateOcrStatus(doc.id, null, OcrStatus.PENDING)
            
            val ocrWork = OneTimeWorkRequestBuilder<OcrWorker>()
                .setInputData(workDataOf(OcrWorker.KEY_DOCUMENT_ID to doc.id))
                .build()

            workManager.enqueueUniqueWork(
                OcrWorker.getWorkName(doc.id),
                androidx.work.ExistingWorkPolicy.REPLACE,
                ocrWork
            )
            
            loadDocument(doc.id) // Update UI to show pending/processing
        }
    }

    private fun currentDoc(): DocumentDetailUiModel? =
        (_uiState.value as? DocumentDetailUiState.Success)?.document
}
