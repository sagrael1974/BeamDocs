package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The documents list workspace: screen state, the event channel and which action runs when.
 *
 * The read side lives in [DocumentsListStreams]; the write side is split by responsibility across
 * [DocumentsDocumentActions] and [DocumentsFolderActions]. Each of them receives [events] as a
 * call parameter rather than returning its events, because the order in which an action announces
 * itself is behaviour: a move clears the selection after it has been announced, a folder delete
 * leaves the filter before it is announced, and a document delete leaves the selection before its
 * count is announced. Startup maintenance is not the list's: the app shell runs it once per
 * process after the library has stayed visible and active (`DocumentsStartupMaintenance`).
 */
@HiltViewModel
class DocumentsViewModel @Inject constructor(
    private val repository: DocumentQueries,
    private val listStreams: DocumentsListStreams,
    private val documentActions: DocumentsDocumentActions,
    private val folderActions: DocumentsFolderActions,
    private val telemetry: DocumentsListTelemetry,
    private val settingsRepository: DocumentSettingsRepository,
    private val analytics: AnalyticsTracker
) : ViewModel() {

    private val emitter = DocumentsListEventEmitter()
    val events = emitter.events

    val scanCount: StateFlow<Int> = settingsRepository.scanCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun trackUpsellShown(source: String) {
        analytics.trackUpsellShown(source)
    }

    fun trackUpsellClicked(source: String) {
        analytics.trackUpsellClicked(source)
    }

    private val _sortOrder = MutableStateFlow(SortOrder.DATE_DESC)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchRevision = MutableStateFlow(DocumentSearchRevision.Initial)

    /** The Search session and query revision of [searchQuery]; a match shows only for the current one. */
    val searchRevision: StateFlow<DocumentSearchRevision> = _searchRevision.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchRevision.value = _searchRevision.value.next(query)
        _searchQuery.value = query
    }

    private val _selectedDocumentIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedDocumentIds: StateFlow<Set<Long>> = _selectedDocumentIds.asStateFlow()

    private val _currentFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)
    val currentFilter: StateFlow<FolderFilter> = _currentFilter.asStateFlow()

    private val _categoryFilter = MutableStateFlow<String?>(null)
    val categoryFilter: StateFlow<String?> = _categoryFilter.asStateFlow()
    private val _quickFilter = MutableStateFlow<QuickFilter?>(null)
    val quickFilter: StateFlow<QuickFilter?> = _quickFilter.asStateFlow()
    private val _topLevelMode = MutableStateFlow(DocumentsTopLevelMode.Home)

    fun setTopLevelMode(mode: DocumentsTopLevelMode) {
        _topLevelMode.value = mode
    }

    fun enterTopLevel(mode: DocumentsTopLevelMode) {
        enter(topLevelEntryView(mode))
    }

    fun enterDocumentList(filter: DocumentListFilter) {
        enter(documentListEntryView(filter))
    }

    private fun enter(view: DocumentsEntryView) {
        _topLevelMode.value = view.topLevelMode
        setSearchQuery("")
        _currentFilter.value = view.currentFilter
        _categoryFilter.value = view.categoryFilter
        _quickFilter.value = view.quickFilter
        clearSelection()
    }

    private val thumbnailResolver = DocumentThumbnailResolver(
        scope = viewModelScope,
        resolveReadableThumbnail = repository::resolveReadableThumbnail
    )
    val resolvedThumbnails: StateFlow<Map<Long, ResolvedThumbnail>> = thumbnailResolver.resolvedThumbnails
    val inFlightThumbnails: StateFlow<Set<ThumbnailRequestKey>> = thumbnailResolver.inFlightThumbnails

    @Volatile
    private var fullLibraryStatePrewarmStarted = false

    /**
     * The one folder subscription; `null` until Room has answered. The list streams wait for it,
     * so their first state never treats "not read yet" as "no folders".
     */
    private val loadedFolders: StateFlow<List<FolderItem>?> = folderActions.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val readFolders: Flow<List<FolderItem>> = loadedFolders.filterNotNull()

    val folders: StateFlow<List<FolderItem>> = loadedFolders
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val dateContextRefreshes = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /** One reference day for the library and Start streams, so both roll over together. */
    private val dateContext = listStreams.dateContexts(dateContextRefreshes)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5000), replay = 1)

    /** Re-reads the reference day, e.g. after the app returns from the background. */
    fun refreshDateContext() {
        dateContextRefreshes.tryEmit(Unit)
    }

    /** Each Retry after a failed read restarts both list streams. */
    private val loadAttempts = MutableStateFlow(0)

    val uiState: StateFlow<DocumentsUiState> = listStreams.library(
        scope = viewModelScope,
        inputs = DocumentsListStreamInputs(
            search = searchRevision,
            sortOrder = sortOrder,
            topLevelMode = _topLevelMode,
            folderFilter = currentFilter,
            categoryFilter = categoryFilter,
            quickFilter = quickFilter,
            folders = readFolders,
            thumbnails = resolvedThumbnails,
            dateContext = dateContext,
            loadAttempts = loadAttempts
        ),
        onEmission = ::updateCurrentThumbnailRefs
    )

    val homeUiState: StateFlow<DocumentsUiState> = listStreams.home(
        scope = viewModelScope,
        inputs = HomeStreamInputs(
            folders = readFolders,
            thumbnails = resolvedThumbnails,
            dateContext = dateContext,
            resolvePreviewThumbnails = thumbnailResolver::resolvePreview,
            libraryOwnsThumbnailRefs = { fullLibraryStatePrewarmStarted },
            loadAttempts = loadAttempts
        ),
        onEmission = ::updateCurrentThumbnailRefs
    )

    private fun updateCurrentThumbnailRefs(
        documents: List<DocumentItem>,
        isCompleteLibrary: Boolean
    ) {
        thumbnailResolver.updateCurrentThumbnailRefs(
            documents = documents,
            isCompleteLibrary = isCompleteLibrary
        )
    }

    fun prewarmFullLibraryState() {
        if (fullLibraryStatePrewarmStarted) return
        fullLibraryStatePrewarmStarted = true
        viewModelScope.launch {
            uiState.collect { }
        }
    }

    internal val entryResetGuard = RouteEntryResetGuard()

    fun onRouteEntered(mode: DocumentsTopLevelMode, filterKey: String?) {
        telemetry.routeEntered(mode, filterKey)
    }

    fun onListFirstDraw(mode: DocumentsTopLevelMode, filterKey: String?) {
        telemetry.listFirstDraw(mode, filterKey)
    }

    fun onThumbnailLoadFailed(documentId: Long, thumbnailRef: String) {
        thumbnailResolver.onThumbnailLoadFailed(documentId, thumbnailRef)
    }

    fun requestThumbnail(documentId: Long, thumbnailRef: String?) {
        thumbnailResolver.requestThumbnail(documentId, thumbnailRef)
    }

    fun onListForegrounded() {
        thumbnailResolver.onForegrounded()
    }

    fun onAction(action: DocumentsAction) {
        when (action) {
            is DocumentsAction.DeleteClick ->
                launchAction { documentActions.requestDeleteConfirmation(emitter, listOf(action.id)) }
            is DocumentsAction.ToggleSelection -> toggleSelection(action.id)
            is DocumentsAction.ClearSelection -> clearSelection()
            is DocumentsAction.BulkMoveOpened -> analytics.trackBulkMoveOpened(_selectedDocumentIds.value.size)
            is DocumentsAction.SingleMoveOpened -> analytics.trackSingleMoveOpened()
            is DocumentsAction.MoveToFolder -> withSelection { ids ->
                folderActions.moveSelection(
                    events = emitter,
                    ids = ids,
                    folderId = action.folderId,
                    clearSelection = ::clearSelection
                )
            }
            is DocumentsAction.CreateAndMoveToFolder -> withSelection { ids ->
                folderActions.createAndMoveSelection(
                    events = emitter,
                    ids = ids,
                    name = action.name,
                    clearSelection = ::clearSelection
                )
            }
            is DocumentsAction.MoveDocumentToFolder ->
                launchAction { folderActions.moveDocument(emitter, action.documentId, action.folderId) }
            is DocumentsAction.CreateAndMoveDocumentToFolder ->
                launchAction { folderActions.createAndMoveDocument(emitter, action.documentId, action.name) }
            is DocumentsAction.DeleteSelected ->
                withSelection { ids -> documentActions.requestDeleteConfirmation(emitter, ids) }
            is DocumentsAction.ShareSelected ->
                withSelection { ids -> documentActions.share(emitter, ids, asSelection = true) }
            is DocumentsAction.ShareClick ->
                launchAction { documentActions.share(emitter, listOf(action.document.id), asSelection = false) }
            is DocumentsAction.ConfirmDelete -> launchAction {
                documentActions.confirmDelete(emitter, action.ids) { deleted ->
                    _selectedDocumentIds.value -= deleted.toSet()
                }
            }
            is DocumentsAction.ToggleFavorite ->
                launchAction { documentActions.toggleFavorite(emitter, action.id, action.isFavorite) }
            is DocumentsAction.SetFilter -> _currentFilter.value = action.filter
            is DocumentsAction.RequestDeleteFolder ->
                launchAction { folderActions.requestDelete(emitter, action.folder) }
            is DocumentsAction.ConfirmDeleteFolder -> launchAction {
                folderActions.confirmDelete(emitter, action.folderId) {
                    leaveFilterOnDeletedFolder(action.folderId)
                }
            }
            is DocumentsAction.RenameFolder ->
                launchAction { folderActions.rename(emitter, action.folderId, action.newName) }
            is DocumentsAction.SetFolderPinned -> launchAction {
                folderActions.setPinned(
                    events = emitter,
                    folderId = action.folderId,
                    pinned = action.pinned,
                    currentPinnedCount = folders.value.count { it.isPinned }
                )
            }
            is DocumentsAction.CreateFolder ->
                launchAction { folderActions.create(emitter, action.name) }
            is DocumentsAction.CreateFolderFromSearch ->
                launchAction { folderActions.createFromSearch(emitter, action.query, folders.value) }
            is DocumentsAction.SetCategoryFilter -> _categoryFilter.value = action.category
            is DocumentsAction.SetQuickFilter -> _quickFilter.value = action.filter
            is DocumentsAction.DeleteReminder ->
                launchAction { documentActions.deleteReminder(emitter, action.reminderId) }

            is DocumentsAction.SignNow ->
                launchAction { documentActions.sign(emitter, action.id, action.thumbnailUri) }
            is DocumentsAction.RetryClick -> loadAttempts.value += 1

            else -> Unit // Handled by Route
        }
    }

    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    /**
     * The selection is read when the action is dispatched, not when its coroutine starts, so an
     * action always operates on the rows that were selected when the user triggered it.
     */
    private fun withSelection(block: suspend (List<Long>) -> Unit) {
        val ids = _selectedDocumentIds.value.toList()
        viewModelScope.launch { block(ids) }
    }

    /** A filter pointing at a folder that no longer exists falls back to the full library. */
    private fun leaveFilterOnDeletedFolder(folderId: Long) {
        val current = _currentFilter.value
        if (current is FolderFilter.Folder && current.id == folderId) {
            _currentFilter.value = FolderFilter.All
        }
    }

    private fun toggleSelection(id: Long) {
        val current = _selectedDocumentIds.value
        val updated = if (current.contains(id)) {
            current - id
        } else {
            current + id
        }
        _selectedDocumentIds.value = updated
        when {
            current.isEmpty() && updated.isNotEmpty() -> analytics.trackSelectionStarted(updated.size)
            current.isNotEmpty() && updated.isEmpty() -> analytics.trackSelectionCleared(current.size)
        }
    }

    private fun clearSelection() {
        val currentCount = _selectedDocumentIds.value.size
        _selectedDocumentIds.value = emptySet()
        if (currentCount > 0) {
            analytics.trackSelectionCleared(currentCount)
        }
    }
}

enum class SortOrder {
    DATE_DESC,
    DATE_ASC,
    DOCUMENT_DATE_DESC,
    DOCUMENT_DATE_ASC,
    NAME_ASC,
    NAME_DESC,
    PAGE_COUNT_DESC
}
