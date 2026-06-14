package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.preferences.ScanPageQuota
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface DocumentDetailController {
    val uiState: StateFlow<DocumentDetailUiState>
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
