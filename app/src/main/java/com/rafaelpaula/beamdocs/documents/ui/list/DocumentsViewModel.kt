package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FREE_FOLDER_LIMIT
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import javax.inject.Inject
import timber.log.Timber

@HiltViewModel
class DocumentsViewModel @Inject constructor(
    private val repository: DocumentsRepository,
    private val foldersRepository: FoldersRepository,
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

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    private val _currentFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)
    val currentFilter: StateFlow<FolderFilter> = _currentFilter.asStateFlow()

    private val _categoryFilter = MutableStateFlow<String?>(null)
    val categoryFilter: StateFlow<String?> = _categoryFilter.asStateFlow()

    val folders: StateFlow<List<FolderItem>> = foldersRepository.getFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val filterInputs = combine(
        currentFilter,
        categoryFilter,
        folders
    ) { filter: FolderFilter, category: String?, folderList: List<FolderItem> ->
        FilterInputs(filter, category, folderList)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DocumentsUiState> = combine(
        searchQuery,
        isPro,
        sortOrder,
        filterInputs
    ) { query: String, pro: Boolean, order: SortOrder, filters: FilterInputs ->
        UiInputs(query, pro, order, filters)
    }.flatMapLatest { (query, pro, order, filters) ->
        val filter = filters.folderFilter
        val catFilter = filters.categoryFilter
        val folderList = filters.folders
            val flow: kotlinx.coroutines.flow.Flow<List<DocumentItem>> = if (query.isNotBlank()) {
                repository.searchDocuments(query, pro)
            } else {
                when (filter) {
                is FolderFilter.All -> repository.getDocuments()
                is FolderFilter.Unfiled -> repository.getDocumentsByFolder(null)
                is FolderFilter.PendingSignature -> repository.getDocuments()
                is FolderFilter.Folder -> repository.getDocumentsByFolder(filter.id)
            }
        }
        
        flow.map { docs: List<DocumentItem> ->
            val sortedDocs = when (order) {
                SortOrder.DATE_DESC -> docs.sortedByDescending { it.createdAt }
                SortOrder.DATE_ASC -> docs.sortedBy { it.createdAt }
                SortOrder.NAME_ASC -> docs.sortedBy { it.fileName }
                SortOrder.NAME_DESC -> docs.sortedByDescending { it.fileName }
                SortOrder.PAGE_COUNT_DESC -> docs.sortedByDescending { it.pageCount }
            }

            val filteredBySignature = if (filter is FolderFilter.PendingSignature) {
                sortedDocs.filter { it.requiresSignature && it.signatureSourceDocumentId == null }
            } else {
                sortedDocs
            }

            val effectiveCategoryFilter = if (pro) catFilter else null
            val filteredByCat = if (effectiveCategoryFilter != null) {
                filteredBySignature.filter { it.category == effectiveCategoryFilter }
            } else {
                filteredBySignature
            }

            val mapped = filteredByCat.map { doc ->
                val name = folderList.find { it.id == doc.folderId }?.name
                doc.toUiModel().copy(folderName = name)
            }

            if (mapped.isEmpty() && filter is FolderFilter.All && query.isEmpty() && folderList.isEmpty()) {
                DocumentsUiState.Empty
            } else {
                DocumentsUiState.Success(mapped)
            }
        }
    }.catch { e ->
        Timber.e(e, "Error observing documents")
        errorTracker.logNonFatal(e, "documents_load_failed")
        emit(DocumentsUiState.Error(R.string.error_load_failed))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DocumentsUiState.Loading
    )

    fun onAction(action: DocumentsAction) {
        when (action) {
            is DocumentsAction.DeleteClick -> deleteDocument(action.id)
            is DocumentsAction.ToggleSelection -> toggleSelection(action.id)
            is DocumentsAction.ClearSelection -> clearSelection()
            is DocumentsAction.MoveToFolder -> moveSelectedToFolder(action.folderId)
            is DocumentsAction.CreateAndMoveToFolder -> createAndMoveToFolder(action.name)
            is DocumentsAction.DeleteSelected -> deleteSelected()
            is DocumentsAction.SetFilter -> setFilter(action.filter)
            is DocumentsAction.RequestDeleteFolder -> requestDeleteFolder(action.folder)
            is DocumentsAction.ConfirmDeleteFolder -> confirmDeleteFolder(action.folderId)
            is DocumentsAction.RenameFolder -> renameFolder(action.folderId, action.newName)
            is DocumentsAction.SetCategoryFilter -> setCategoryFilter(action.category)
            else -> Unit // Handled by Route
        }
    }

    private val _events = kotlinx.coroutines.flow.MutableSharedFlow<DocumentsEvent>()
    val events = _events.asSharedFlow()

    private fun toggleSelection(id: Long) {
        val current = _selectedIds.value
        _selectedIds.value = if (current.contains(id)) {
            current - id
        } else {
            current + id
        }
    }

    private fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    private fun setFilter(filter: FolderFilter) {
        _currentFilter.value = filter
    }

    private fun setCategoryFilter(category: String?) {
        _categoryFilter.value = category
    }

    private fun moveSelectedToFolder(folderId: Long?) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return

        viewModelScope.launch {
            try {
                repository.moveDocumentsToFolder(ids, folderId)
                ids.forEach { id ->
                    val category = repository.getDocument(id)?.category
                    foldersRepository.recordFolderPreference(category, folderId)
                }
                val folderName = foldersRepository.getFolderById(folderId ?: -1L)?.name
                _events.emit(DocumentsEvent.DocumentsMoved(ids.size, folderName, folderId))
                clearSelection()
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "move_documents_failed")
            }
        }
    }

    private fun createAndMoveToFolder(name: String) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return

        viewModelScope.launch {
            try {
                if (!isPro.value && folders.value.size >= FREE_FOLDER_LIMIT) {
                    _events.emit(DocumentsEvent.FolderLimitReached(FREE_FOLDER_LIMIT))
                    return@launch
                }

                val newId = foldersRepository.createFolder(name)
                repository.moveDocumentsToFolder(ids, newId)
                ids.forEach { id ->
                    val category = repository.getDocument(id)?.category
                    foldersRepository.recordFolderPreference(category, newId)
                }
                _events.emit(DocumentsEvent.DocumentsMoved(ids.size, name, newId))
                clearSelection()
            } catch (e: FolderException.FolderAlreadyExists) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_already_exists))
            } catch (e: FolderException.FolderNameTooLong) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_name_too_long))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "create_move_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_folder_create_failed))
            }
        }
    }

    private fun deleteSelected() {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return

        viewModelScope.launch {
            try {
                ids.forEach { repository.deleteDocument(it) }
                _events.emit(DocumentsEvent.DocumentDeleted) // Reuse or add BatchDeleted
                clearSelection()
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "delete_selected_failed")
            }
        }
    }

    private fun deleteDocument(id: Long) {
        viewModelScope.launch {
            try {
                repository.deleteDocument(id)
                _events.emit(DocumentsEvent.DocumentDeleted)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "delete_document_failed")
            }
        }
    }

    private fun requestDeleteFolder(folder: FolderItem) {
        viewModelScope.launch {
            try {
                val count = repository.getDocumentCountByFolder(folder.id)
                _events.emit(DocumentsEvent.ShowFolderOptions(folder, count))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "request_delete_folder_failed")
            }
        }
    }

    private fun confirmDeleteFolder(folderId: Long) {
        viewModelScope.launch {
            try {
                val count = repository.getDocumentCountByFolder(folderId)
                foldersRepository.deleteFolderKeepingDocuments(folderId)
                
                // If we are currently filtering by this folder, go back to ALL
                val current = _currentFilter.value
                if (current is FolderFilter.Folder && current.id == folderId) {
                    _currentFilter.value = FolderFilter.All
                }
                
                _events.emit(DocumentsEvent.FolderDeleted(count))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "confirm_delete_folder_failed")
            }
        }
    }

    private fun renameFolder(folderId: Long, newName: String) {
        viewModelScope.launch {
            try {
                foldersRepository.renameFolder(folderId, newName)
                _events.emit(DocumentsEvent.FolderRenamed)
            } catch (e: FolderException.FolderAlreadyExists) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_already_exists))
            } catch (e: FolderException.FolderNameTooLong) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_name_too_long))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "rename_folder_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_folder_rename_failed))
            }
        }
    }
}

private data class FilterInputs(
    val folderFilter: FolderFilter,
    val categoryFilter: String?,
    val folders: List<FolderItem>
)
private data class UiInputs(
    val query: String,
    val isPro: Boolean,
    val sortOrder: SortOrder,
    val filters: FilterInputs
)

sealed class DocumentsEvent {
    object DocumentDeleted : DocumentsEvent()
    /** [folderName] is null when documents are moved to unfiled (no folder). UI maps null to [R.string.unfiled_documents]. */
    data class DocumentsMoved(val count: Int, val folderName: String?, val folderId: Long?) : DocumentsEvent()
    data class FolderDeleted(val documentCount: Int) : DocumentsEvent()
    data class ShowFolderOptions(val folder: FolderItem, val count: Int) : DocumentsEvent()
    object FolderRenamed : DocumentsEvent()
    data class FolderLimitReached(val limit: Int) : DocumentsEvent()
    /** [messageRes] is a string resource ID – no hardcoded strings in ViewModel. */
    data class Error(@StringRes val messageRes: Int) : DocumentsEvent()
}



enum class SortOrder {
    DATE_DESC,
    DATE_ASC,
    NAME_ASC,
    NAME_DESC,
    PAGE_COUNT_DESC
}
