package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import javax.inject.Inject

@HiltViewModel
class DocumentsViewModel @Inject constructor(
    private val repository: DocumentsRepository,
    private val settingsRepository: SettingsRepository,
    private val purchaseManager: PurchaseManager,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker
) : ViewModel() {

    val scanCount: StateFlow<Int> = settingsRepository.scanCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val isPro: StateFlow<Boolean> = purchaseManager.isProUnlockedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun trackUpsellShown(source: String) {
        analytics.trackUpsellShown(source)
    }

    fun trackUpsellClicked(source: String) {
        analytics.trackUpsellClicked(source)
    }

    private val _sortOrder = MutableStateFlow(SortOrder.DATE_DESC)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    fun setSortOrder(order: SortOrder) {
        if (isPro.value) {
            _sortOrder.value = order
        }
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private val _uiState = MutableStateFlow<DocumentsUiState>(DocumentsUiState.Loading)
    val uiState: StateFlow<DocumentsUiState> = _uiState.asStateFlow()

    init {
        observeDocuments()
    }

    private var observeJob: Job? = null

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observeDocuments() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            combine(
                searchQuery,
                isPro
            ) { query, pro ->
                if (query.isBlank()) {
                    repository.getDocuments()
                } else {
                    repository.searchDocuments(query, pro)
                }
            }.flatMapLatest { it }
                .combine(sortOrder) { docs, order ->
                    when (order) {
                        SortOrder.DATE_DESC -> docs.sortedByDescending { it.createdAt }
                        SortOrder.DATE_ASC -> docs.sortedBy { it.createdAt }
                        SortOrder.NAME_ASC -> docs.sortedBy { it.fileName }
                        SortOrder.NAME_DESC -> docs.sortedByDescending { it.fileName }
                        SortOrder.SIZE_DESC -> docs.sortedByDescending { it.pageCount }
                        SortOrder.PAGE_COUNT_DESC -> docs.sortedByDescending { it.pageCount }
                    }
                }
                .catch { e ->
                    errorTracker.logNonFatal(e, "documents_load_failed")
                    _uiState.value = DocumentsUiState.Error("Nie udało się załadować dokumentów.")
                }
                .collect { docs ->
                    _uiState.value = if (docs.isEmpty()) {
                        if (searchQuery.value.isNotEmpty()) {
                            DocumentsUiState.Empty // Maybe add a specific SearchEmpty state later
                        } else {
                            DocumentsUiState.Empty
                        }
                    } else {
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
            is DocumentsAction.ShareClick,
            is DocumentsAction.ConfirmRename,
            is DocumentsAction.CancelScan,
            is DocumentsAction.SortClick,
            is DocumentsAction.ChangeSortOrder -> Unit // Handled by Route
            is DocumentsAction.SearchQueryChanged -> Unit // Handled by Route directly or delegated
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

enum class SortOrder {
    DATE_DESC,
    DATE_ASC,
    NAME_ASC,
    NAME_DESC,
    SIZE_DESC,
    PAGE_COUNT_DESC
}
