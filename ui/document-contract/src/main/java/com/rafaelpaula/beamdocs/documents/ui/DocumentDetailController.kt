package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.preferences.ScanPageQuota
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface DocumentDetailController {
    val uiState: StateFlow<DocumentDetailUiState>
    val preSaveHeaderRecognition: StateFlow<PreSaveHeaderRecognitionUiState>
    val events: Flow<DocumentDetailEvent>
    val isPro: StateFlow<Boolean>
    val folders: StateFlow<List<FolderItem>>
    val scanPageQuota: StateFlow<ScanPageQuota>

    fun loadDocument(id: Long)
    fun onAction(action: DocumentDetailAction)
    fun onShareCompleted()
    fun onShareFailed(errorType: String)
    fun onOpenFailed(errorType: String)
    fun onPrintFailed(errorType: String)
}

data class PreSaveHeaderRecognitionUiState(
    val status: PreSaveHeaderRecognitionStatus = PreSaveHeaderRecognitionStatus.IDLE,
    val result: PreSaveHeaderRecognitionResult? = null,
    val source: PreSaveHeaderRecognitionSource = PreSaveHeaderRecognitionSource.FINAL
) {
    val isHighConfidence: Boolean
        get() = result?.confidenceBand == com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderConfidenceBand.HIGH

    val hasSuggestion: Boolean
        get() = result?.hasSuggestion == true

    companion object {
        val Idle = PreSaveHeaderRecognitionUiState()
        val Running = PreSaveHeaderRecognitionUiState(status = PreSaveHeaderRecognitionStatus.RUNNING)
    }
}

enum class PreSaveHeaderRecognitionSource {
    STAGED,
    FINAL
}

data class PreSaveHeaderRecognitionSeed(
    val sessionId: String,
    val documentId: Long,
    val status: PreSaveHeaderRecognitionStatus,
    val result: PreSaveHeaderRecognitionResult?,
    val source: PreSaveHeaderRecognitionSource
)
