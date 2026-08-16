package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.documents.domain.reminders.DeleteDocumentReminderUseCase
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreateFromQueryPolicy
import com.rafaelpaula.beamdocs.documents.ui.list.folders.MaxPinnedFolders
import com.rafaelpaula.beamdocs.documents.ui.reminders.buildReminderUiModels
import com.rafaelpaula.beamdocs.documents.ui.reminders.upcomingHomeReminders
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject

@HiltViewModel
class DocumentsViewModel @Inject constructor(
    private val repository: DocumentsRepository,
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val remindersRepository: DocumentRemindersRepository,
    private val foldersRepository: FoldersRepository,
    private val settingsRepository: DocumentSettingsRepository,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker,
    private val stringResourceProvider: StringResourceProvider,
    private val ocrScheduler: OcrScheduler,
    private val deleteDocumentReminder: DeleteDocumentReminderUseCase,
    private val thumbnailRepairScheduler: DocumentThumbnailRepairScheduler,
    private val dispatchers: CoroutineDispatchers,
    private val privacyLogger: PrivacyLogger
) : ViewModel() {

    init {
        scheduleStartupMaintenance()
    }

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

    fun setSearchQuery(query: String) {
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
        _topLevelMode.value = mode
        _searchQuery.value = ""
        _currentFilter.value = FolderFilter.All
        _categoryFilter.value = null
        _quickFilter.value = null
        clearSelection()
    }

    fun enterDocumentList(filter: DocumentListFilter) {
        _topLevelMode.value = DocumentsTopLevelMode.Home
        _searchQuery.value = ""
        _currentFilter.value = when (filter) {
            DocumentListFilter.ALL,
            DocumentListFilter.RECENT -> FolderFilter.All
            DocumentListFilter.UNASSIGNED -> FolderFilter.Unfiled
        }
        _categoryFilter.value = null
        _quickFilter.value = when (filter) {
            DocumentListFilter.ALL,
            DocumentListFilter.UNASSIGNED -> null
            DocumentListFilter.RECENT -> QuickFilter.Recent
        }
        clearSelection()
    }

    private val _resolvedThumbnails = MutableStateFlow<Map<Long, ResolvedThumbnail>>(emptyMap())
    val resolvedThumbnails: StateFlow<Map<Long, ResolvedThumbnail>> = _resolvedThumbnails.asStateFlow()

    private val _inFlightThumbnails = MutableStateFlow<Set<ThumbnailRequestKey>>(emptySet())
    val inFlightThumbnails: StateFlow<Set<ThumbnailRequestKey>> = _inFlightThumbnails.asStateFlow()

    private val currentThumbnailRefs = MutableStateFlow<Map<Long, String?>>(emptyMap())
    private val thumbnailResolveSemaphore = Semaphore(THUMBNAIL_RESOLVE_CONCURRENCY)
    private var fullLibraryStatePrewarmStarted = false

    val folders: StateFlow<List<FolderItem>> = foldersRepository.getFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val filterInputs = combine(
        _topLevelMode,
        currentFilter,
        categoryFilter,
        folders,
        quickFilter
    ) { mode: DocumentsTopLevelMode,
        filter: FolderFilter,
        category: String?,
        folderList: List<FolderItem>,
        activeQuickFilter: QuickFilter? ->
        FilterInputs(mode, filter, category, folderList, activeQuickFilter)
    }

    // Kept outside the filter combine on purpose: re-subscribing these sources on every
    // filter change made the library reload from Room, so the screen rendered one stale
    // frame (unfiltered documents) before the folder content arrived.
    private val documentsSource: Flow<DocumentsSourceData> = flow {
        emitAll(
            combine(
                repository.getDocuments(),
                remindersRepository.observeCommittedReminders(),
                resolvedThumbnails
            ) { docs: List<DocumentItem>,
                reminders: List<DocumentReminder>,
                thumbnailMap: Map<Long, ResolvedThumbnail> ->
                DocumentsSourceData(documents = docs, reminders = reminders, thumbnails = thumbnailMap)
            }
        )
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val uiState: StateFlow<DocumentsUiState> = combine(
        searchQuery.debounce(300),
        sortOrder,
        filterInputs,
        documentsSource
    ) { query: String, order: SortOrder, filters: FilterInputs, source: DocumentsSourceData ->
        val catFilter = filters.categoryFilter
        val folderList = filters.folders
        val folderNamesById = folderList.associate { folder -> folder.id to folder.name }
        val activeQuickFilter = filters.quickFilter
        val docs = source.documents
        val reminders = source.reminders
        val thumbnailMap = source.thumbnails
        val startedAt = System.currentTimeMillis()
        val filter = filters.folderFilter
        val sortedDocs = when (order) {
            SortOrder.DATE_DESC -> docs.sortedByDescending { it.createdAt }
            SortOrder.DATE_ASC -> docs.sortedBy { it.createdAt }
            SortOrder.NAME_ASC -> docs.sortedBy { it.fileName }
            SortOrder.NAME_DESC -> docs.sortedByDescending { it.fileName }
            SortOrder.PAGE_COUNT_DESC -> docs.sortedByDescending { it.pageCount }
        }

        val mapped = sortedDocs.map { doc ->
            val name = doc.folderId?.let(folderNamesById::get)
            doc.toUiModel()
                .withResolvedThumbnail(thumbnailMap[doc.id])
                .copy(folderName = name)
        }
        val allReminderUiModels = buildReminderUiModels(
            reminders = reminders,
            documents = mapped,
            includeMissingDocuments = true
        )
        val homeReminderUiModels = upcomingHomeReminders(allReminderUiModels)

        val nowMillis = System.currentTimeMillis()
        val homeViewCounts = HomeViewCounts(
            all = mapped.size,
            unfiled = applyQuickFilter(mapped, QuickFilter.Unfiled, nowMillis).size,
            recent = applyQuickFilter(mapped, QuickFilter.Recent, nowMillis).size,
            thisMonth = applyQuickFilter(mapped, QuickFilter.ThisMonth, nowMillis).size,
            receipts = applyQuickFilter(mapped, QuickFilter.Receipts, nowMillis).size,
            invoices = applyQuickFilter(mapped, QuickFilter.Invoices, nowMillis).size
        )

        val filteredByView = when (filters.topLevelMode) {
            DocumentsTopLevelMode.Favorites -> mapped.filter { it.isFavorite }
            DocumentsTopLevelMode.Home,
            DocumentsTopLevelMode.Folders -> when (filter) {
                is FolderFilter.All -> mapped
                is FolderFilter.Unfiled -> mapped.filter { it.folderId == null }
                is FolderFilter.Folder -> mapped.filter { it.folderId == filter.id }
            }
        }

        val filteredByCat = if (catFilter != null) {
            filteredByView.filter { it.category == catFilter }
        } else {
            filteredByView
        }

        val quickFilteredDocs = applyQuickFilter(
            documents = filteredByCat,
            filter = activeQuickFilter,
            nowMillis = nowMillis
        )

        val finalDocs = if (query.isNotBlank()) {
            quickFilteredDocs.filter { uiModel ->
                val translatedCategory = uiModel.categoryLabel?.let { stringResourceProvider.getString(it) }
                DocumentSearchMatcher.matchesSearchQuery(uiModel, query, translatedCategory)
            }
        } else {
            quickFilteredDocs
        }

        val state = if (
            finalDocs.isEmpty() &&
            filters.topLevelMode != DocumentsTopLevelMode.Favorites &&
            filter is FolderFilter.All &&
            query.isEmpty() &&
            mapped.isEmpty() &&
            folderList.isEmpty() &&
            activeQuickFilter == null
        ) {
            DocumentsUiState.Empty
        } else {
            DocumentsUiState.Success(
                documents = finalDocs,
                homeViewCounts = homeViewCounts,
                homeReminders = homeReminderUiModels,
                allReminders = allReminderUiModels
            )
        }
        logUiStateTiming(
            startedAt = startedAt,
            inputCount = docs.size,
            finalCount = finalDocs.size,
            folderCount = folderList.size,
            reminderCount = reminders.size,
            queryActive = query.isNotBlank(),
            quickFilterActive = activeQuickFilter != null,
            state = when (state) {
                DocumentsUiState.Empty -> "empty"
                is DocumentsUiState.Success -> "success"
                is DocumentsUiState.Error -> "error"
                DocumentsUiState.Loading -> "loading"
            }
        )
        DocumentsUiStateEmission(
            state = state,
            documents = docs,
            isCompleteLibrary = true
        )
    }.flowOn(dispatchers.default)
        .onEach { emission ->
            updateCurrentThumbnailRefs(
                documents = emission.documents,
                isCompleteLibrary = emission.isCompleteLibrary
            )
        }
        .map { emission ->
            emission.state
        }
        .catch { e ->
            privacyLogger.error(SafeErrorCode.of("documents_observe_failed"))
            errorTracker.logNonFatal(e, "documents_load_failed")
            emit(DocumentsUiState.Error(R.string.error_load_failed))
        }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DocumentsUiState.Loading
    )

    private val homeRecentDocuments = combine(
        repository.getRecentDocuments(HOME_RECENT_PREVIEW_LIMIT),
        repository.getRecentDocuments(RECENT_LIMIT)
    ) { previewDocs, recentDocs ->
        HomeRecentDocuments(previewDocs = previewDocs, recentDocs = recentDocs)
    }

    val homeUiState: StateFlow<DocumentsUiState> = combine(
        homeRecentDocuments,
        repository.getDocumentCount(),
        remindersRepository.observeCommittedReminders(),
        resolvedThumbnails,
        folders
    ) { homeRecent: HomeRecentDocuments,
        documentCount: Int,
        reminders: List<DocumentReminder>,
        thumbnailMap: Map<Long, ResolvedThumbnail>,
        folderList: List<FolderItem> ->
        val startedAt = System.currentTimeMillis()
        val docs = homeRecent.previewDocs
        val folderNamesById = folderList.associate { folder -> folder.id to folder.name }
        val mapped = docs.map { doc ->
            val name = doc.folderId?.let(folderNamesById::get)
            doc.toUiModel()
                .withResolvedThumbnail(thumbnailMap[doc.id])
                .copy(folderName = name)
        }
        val allReminderUiModels = buildReminderUiModels(
            reminders = reminders,
            documents = mapped,
            includeMissingDocuments = true
        )
        val homeReminderUiModels = upcomingHomeReminders(allReminderUiModels)
        val nowMillis = System.currentTimeMillis()
        val state = if (documentCount == 0 && folderList.isEmpty() && homeReminderUiModels.isEmpty()) {
            DocumentsUiState.Empty
        } else {
            DocumentsUiState.Success(
                documents = mapped,
                homeViewCounts = HomeViewCounts(
                    all = documentCount,
                    unfiled = applyQuickFilter(mapped, QuickFilter.Unfiled, nowMillis).size,
                    recent = homeRecent.recentDocs.size,
                    thisMonth = applyQuickFilter(mapped, QuickFilter.ThisMonth, nowMillis).size,
                    receipts = applyQuickFilter(mapped, QuickFilter.Receipts, nowMillis).size,
                    invoices = applyQuickFilter(mapped, QuickFilter.Invoices, nowMillis).size
                ),
                homeReminders = homeReminderUiModels,
                allReminders = allReminderUiModels
            )
        }
        logUiStateTiming(
            startedAt = startedAt,
            inputCount = docs.size,
            finalCount = mapped.size,
            folderCount = folderList.size,
            reminderCount = reminders.size,
            queryActive = false,
            quickFilterActive = false,
            state = when (state) {
                DocumentsUiState.Empty -> "home_empty"
                is DocumentsUiState.Success -> "home_success"
                is DocumentsUiState.Error -> "home_error"
                DocumentsUiState.Loading -> "home_loading"
            }
        )
        DocumentsUiStateEmission(
            state = state,
            documents = docs,
            isCompleteLibrary = false
        )
    }.flowOn(dispatchers.default)
        .onEach { emission ->
            updateCurrentThumbnailRefs(
                documents = emission.documents,
                isCompleteLibrary = emission.isCompleteLibrary
            )
        }
        .map { emission ->
            emission.state
        }
        .catch { e ->
            privacyLogger.error(SafeErrorCode.of("documents_home_observe_failed"))
            errorTracker.logNonFatal(e, "documents_home_load_failed")
            emit(DocumentsUiState.Error(R.string.error_load_failed))
        }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DocumentsUiState.Success(documents = emptyList())
    )

    fun prewarmFullLibraryState() {
        if (fullLibraryStatePrewarmStarted) return
        fullLibraryStatePrewarmStarted = true
        viewModelScope.launch {
            uiState.collect { }
        }
    }

    fun onRouteEntered(mode: DocumentsTopLevelMode, filterKey: String?) {
        logRouteEvent(
            event = "route_entered",
            mode = mode,
            filterKey = filterKey,
            phase = "navigation"
        )
    }

    fun onListFirstDraw(mode: DocumentsTopLevelMode, filterKey: String?) {
        logRouteEvent(
            event = "list_first_draw",
            mode = mode,
            filterKey = filterKey,
            phase = "draw"
        )
    }

    fun requestThumbnail(documentId: Long, thumbnailRef: String?) {
        val ref = thumbnailRef?.takeIf { it.isNotBlank() } ?: return
        val key = ThumbnailRequestKey(documentId = documentId, ref = ref)
        val currentResolved = _resolvedThumbnails.value[documentId]
        if (currentResolved?.ref == ref && currentResolved.isReadableCachePresent()) return
        if (currentResolved?.ref == ref) {
            _resolvedThumbnails.update { current -> current - documentId }
        }
        if (key in _inFlightThumbnails.value) return

        _inFlightThumbnails.update { it + key }
        viewModelScope.launch {
            try {
                val readablePath = thumbnailResolveSemaphore.withPermit {
                    repository.resolveReadableThumbnail(ref)
                } ?: return@launch
                if (currentThumbnailRefs.value[documentId] == ref) {
                    _resolvedThumbnails.update { current ->
                        current + (documentId to ResolvedThumbnail(ref = ref, readablePath = readablePath))
                    }
                }
            } finally {
                _inFlightThumbnails.update { it - key }
            }
        }
    }

    fun invalidateReadableThumbnailCache() {
        _resolvedThumbnails.value = emptyMap()
    }

    fun onAction(action: DocumentsAction) {
        when (action) {
            is DocumentsAction.DeleteClick -> deleteDocument(action.id)
            is DocumentsAction.ToggleSelection -> toggleSelection(action.id)
            is DocumentsAction.ClearSelection -> clearSelection()
            is DocumentsAction.BulkMoveOpened -> analytics.trackBulkMoveOpened(_selectedDocumentIds.value.size)
            is DocumentsAction.SingleMoveOpened -> analytics.trackSingleMoveOpened()
            is DocumentsAction.MoveToFolder -> moveSelectedToFolder(action.folderId)
            is DocumentsAction.CreateAndMoveToFolder -> createAndMoveToFolder(action.name)
            is DocumentsAction.MoveDocumentToFolder -> moveDocumentToFolder(action.documentId, action.folderId)
            is DocumentsAction.CreateAndMoveDocumentToFolder -> createAndMoveDocumentToFolder(action.documentId, action.name)
            is DocumentsAction.DeleteSelected -> deleteSelected()
            is DocumentsAction.ShareSelected -> shareSelected()
            is DocumentsAction.ConfirmDelete -> confirmDelete(action.ids)
            is DocumentsAction.ToggleFavorite -> toggleFavorite(action.id, action.isFavorite)
            is DocumentsAction.SetFilter -> setFilter(action.filter)
            is DocumentsAction.RequestDeleteFolder -> requestDeleteFolder(action.folder)
            is DocumentsAction.ConfirmDeleteFolder -> confirmDeleteFolder(action.folderId)
            is DocumentsAction.RenameFolder -> renameFolder(action.folderId, action.newName)
            is DocumentsAction.SetFolderPinned -> setFolderPinned(action.folderId, action.pinned)
            is DocumentsAction.CreateFolder -> createFolder(action.name)
            is DocumentsAction.CreateFolderFromSearch -> createFolderFromSearch(action.query)
            is DocumentsAction.SetCategoryFilter -> setCategoryFilter(action.category)
            is DocumentsAction.SetQuickFilter -> setQuickFilter(action.filter)
            is DocumentsAction.DeleteReminder -> deleteReminder(action.reminderId)

            is DocumentsAction.SignNow -> signDocument(action.id)

            else -> Unit // Handled by Route
        }
    }

    private fun signDocument(id: Long) {
        viewModelScope.launch {
            try {
                _events.emit(DocumentsEvent.NavigateToSignDocument(id))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "sign_document_action_failed")
                _events.emit(DocumentsEvent.Error(R.string.signature_error_document))
            }
        }
    }

    private fun toggleFavorite(id: Long, isFavorite: Boolean) {
        viewModelScope.launch {
            try {
                repository.updateFavorite(id, isFavorite)
                _events.emit(DocumentsEvent.FavoriteChanged(isFavorite))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "toggle_favorite_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_save_changes_failed))
            }
        }
    }

    private val _events = kotlinx.coroutines.flow.MutableSharedFlow<DocumentsEvent>(extraBufferCapacity = 10)
    val events = _events.asSharedFlow()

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

    private fun setFilter(filter: FolderFilter) {
        _currentFilter.value = filter
    }

    private fun setCategoryFilter(category: String?) {
        _categoryFilter.value = category
    }

    private fun setQuickFilter(filter: QuickFilter?) {
        _quickFilter.value = filter
    }

    private fun moveSelectedToFolder(folderId: Long?) {
        val ids = _selectedDocumentIds.value.toList()
        if (ids.isEmpty()) return

        viewModelScope.launch {
            moveDocuments(
                ids = ids,
                folderId = folderId,
                clearSelectionAfterMove = true,
                analyticsSource = MoveAnalyticsSource.Bulk
            )
        }
    }

    private fun createAndMoveToFolder(name: String) {
        val ids = _selectedDocumentIds.value.toList()
        if (ids.isEmpty()) return

        viewModelScope.launch {
            try {
                val newId = foldersRepository.createFolder(name)
                moveDocuments(
                    ids = ids,
                    folderId = newId,
                    clearSelectionAfterMove = true,
                    analyticsSource = MoveAnalyticsSource.Bulk,
                    knownFolderName = name
                )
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

    private fun shareSelected() {
        val ids = _selectedDocumentIds.value.toList()
        if (ids.isEmpty()) return

        viewModelScope.launch {
            try {
                val documents = ids.mapNotNull { repository.getDocument(it) }
                if (documents.isEmpty()) {
                    _events.emit(DocumentsEvent.Error(R.string.error_share_no_app))
                    return@launch
                }
                _events.emit(DocumentsEvent.ShareSelectedDocuments(documents))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "share_selected_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_share_no_app))
            }
        }
    }

    private fun deleteSelected() {
        val ids = _selectedDocumentIds.value.toList()
        if (ids.isEmpty()) return

        viewModelScope.launch {
            _events.emit(DocumentsEvent.RequestDeleteConfirmation(ids))
        }
    }

    private fun deleteDocument(id: Long) {
        viewModelScope.launch {
            _events.emit(DocumentsEvent.RequestDeleteConfirmation(listOf(id)))
        }
    }

    private fun confirmDelete(ids: List<Long>) {
        if (ids.isEmpty()) return

        viewModelScope.launch {
            try {
                ids.forEach { id ->
                    ocrScheduler.cancel(id)
                    repository.deleteDocument(id)
                }
                _selectedDocumentIds.value -= ids.toSet()
                _events.emit(DocumentsEvent.DocumentsDeleted(ids.size))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "confirm_delete_document_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_delete_failed))
            }
        }
    }

    private fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            try {
                deleteDocumentReminder(reminderId)
                _events.emit(DocumentsEvent.ReminderDeleted)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "delete_reminder_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_delete_failed))
            }
        }
    }

    private fun moveDocumentToFolder(documentId: Long, folderId: Long?) {
        viewModelScope.launch {
            moveDocuments(
                ids = listOf(documentId),
                folderId = folderId,
                clearSelectionAfterMove = false,
                analyticsSource = MoveAnalyticsSource.Single
            )
        }
    }

    private fun createAndMoveDocumentToFolder(documentId: Long, name: String) {
        viewModelScope.launch {
            try {
                val newId = foldersRepository.createFolder(name)
                moveDocuments(
                    ids = listOf(documentId),
                    folderId = newId,
                    clearSelectionAfterMove = false,
                    analyticsSource = MoveAnalyticsSource.Single,
                    knownFolderName = name
                )
            } catch (e: FolderException.FolderAlreadyExists) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_already_exists))
            } catch (e: FolderException.FolderNameTooLong) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_name_too_long))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "create_single_move_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_folder_create_failed))
            }
        }
    }

    private suspend fun moveDocuments(
        ids: List<Long>,
        folderId: Long?,
        clearSelectionAfterMove: Boolean,
        analyticsSource: MoveAnalyticsSource,
        knownFolderName: String? = null
    ) {
        if (ids.isEmpty()) return

        try {
            val documents = ids.mapNotNull { id -> repository.getDocument(id) }
            if (documents.isEmpty()) return

            if (documents.all { it.folderId == folderId }) {
                trackMoveCompleted(analyticsSource, documents.size, MOVE_TARGET_SAME_NOOP)
                if (clearSelectionAfterMove) clearSelection()
                return
            }

            repository.moveDocumentsToFolder(documents.map { it.id }, folderId)
            documents.forEach { document ->
                foldersRepository.recordFolderPreference(document.category, folderId)
            }
            val folderName = knownFolderName ?: foldersRepository.getFolderById(folderId ?: -1L)?.name
            trackMoveCompleted(analyticsSource, documents.size, moveTargetType(folderId))
            _events.emit(DocumentsEvent.DocumentsMoved(documents.size, folderName, folderId))
            if (clearSelectionAfterMove) clearSelection()
        } catch (e: Exception) {
            errorTracker.logNonFatal(e, "move_documents_failed")
            _events.emit(DocumentsEvent.Error(R.string.error_move_failed))
        }
    }

    private fun trackMoveCompleted(source: MoveAnalyticsSource, count: Int, targetType: String) {
        when (source) {
            MoveAnalyticsSource.Bulk -> analytics.trackBulkMoveCompleted(count, targetType)
            MoveAnalyticsSource.Single -> analytics.trackSingleMoveCompleted(targetType)
        }
    }

    private fun moveTargetType(folderId: Long?): String {
        return if (folderId == null) MOVE_TARGET_UNFILED else MOVE_TARGET_FOLDER
    }

    private fun requestDeleteFolder(folder: FolderItem) {
        viewModelScope.launch {
            try {
                val count = repository.getDocumentCountByFolder(folder.id)
                _events.emit(DocumentsEvent.ShowFolderOptions(folder, count))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "request_delete_folder_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_load_failed))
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
                _events.emit(DocumentsEvent.Error(R.string.error_delete_failed))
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

    private fun setFolderPinned(folderId: Long, pinned: Boolean) {
        viewModelScope.launch {
            try {
                if (pinned && folders.value.count { it.isPinned } >= MaxPinnedFolders) {
                    _events.emit(DocumentsEvent.Error(R.string.folder_pin_limit_reached))
                    return@launch
                }
                foldersRepository.setFolderPinned(folderId, pinned)
                _events.emit(DocumentsEvent.FolderPinnedChanged(pinned))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "set_folder_pinned_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_save_changes_failed))
            }
        }
    }

    private fun createFolder(name: String) {
        viewModelScope.launch {
            try {
                val folderId = foldersRepository.createFolder(name)
                val folder = foldersRepository.getFolderById(folderId) ?: return@launch
                _events.emit(DocumentsEvent.FolderCreated(folder))
            } catch (e: FolderException.FolderAlreadyExists) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_already_exists))
            } catch (e: FolderException.FolderNameTooLong) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_name_too_long))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "create_folder_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_folder_create_failed))
            }
        }
    }

    private fun createFolderFromSearch(query: String) {
        viewModelScope.launch {
            val folderName = FolderHubCreateFromQueryPolicy.candidate(query, folders.value)
            if (folderName == null) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_create_from_search_invalid))
                return@launch
            }
            try {
                val folderId = foldersRepository.createFolder(folderName)
                val folder = foldersRepository.getFolderById(folderId)
                    ?: FolderItem(id = folderId, name = folderName, createdAt = System.currentTimeMillis())
                _events.emit(DocumentsEvent.FolderCreatedFromSearch(folder))
            } catch (e: FolderException.FolderAlreadyExists) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_already_exists))
            } catch (e: FolderException.FolderNameTooLong) {
                _events.emit(DocumentsEvent.Error(R.string.error_folder_name_too_long))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "create_folder_from_search_failed")
                _events.emit(DocumentsEvent.Error(R.string.error_folder_create_failed))
            }
        }
    }

    private fun scheduleStartupMaintenance() {
        viewModelScope.launch {
            delay(STARTUP_MAINTENANCE_DELAY_MS)
            cleanupStalePendingDrafts()
            enqueueThumbnailRepair()
        }
    }

    private suspend fun cleanupStalePendingDrafts() {
        val startedAt = System.currentTimeMillis()
        try {
            val cutoffMillis = System.currentTimeMillis() - PENDING_DRAFT_CLEANUP_AGE_MS
            val deletedIds = repository.cleanupPendingDocumentsOlderThan(cutoffMillis)
            val sessionCleanupResult = pendingScanSessionRepository.cleanupExpiredSessions()
            deletedIds.forEach(ocrScheduler::cancel)
            if (deletedIds.isNotEmpty()) {
                privacyLogger.debug(
                    SafeErrorCode.of("stale_pending_drafts_cleaned"),
                    PrivacyMetadata.of("count" to PrivacySafeString.count(deletedIds.size))
                )
            }
            if (sessionCleanupResult.deletedSessionCount > 0) {
                privacyLogger.debug(
                    SafeErrorCode.of("stale_pending_sessions_cleaned"),
                    PrivacyMetadata.of("count" to PrivacySafeString.count(sessionCleanupResult.deletedSessionCount))
                )
            }
            logCleanupPendingDraftsTiming(startedAt, status = "ready", deletedCount = deletedIds.size)
        } catch (e: Exception) {
            errorTracker.logNonFatal(e, "cleanup_pending_drafts_failed")
            logCleanupPendingDraftsTiming(startedAt, status = "failed", deletedCount = 0)
        }
    }

    private fun enqueueThumbnailRepair() {
        val startedAt = System.currentTimeMillis()
        try {
            thumbnailRepairScheduler.enqueue()
            privacyLogger.debug(
                SafeErrorCode.of("thumbnail_repair_enqueue_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                    "status" to PrivacySafeString.safe("enqueued")
                )
            )
        } catch (e: Exception) {
            errorTracker.logNonFatal(e, "enqueue_thumbnail_repair_failed")
            privacyLogger.warn(
                SafeErrorCode.of("thumbnail_repair_enqueue_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                    "status" to PrivacySafeString.safe("failed")
                )
            )
        }
    }

    /**
     * [isCompleteLibrary] must be false when [documents] is only a slice of the library (e.g. the
     * home preview). A partial list may only refresh the refs it knows about – pruning by it would
     * evict the resolved thumbnails of every other document and make [requestThumbnail] drop their
     * results as stale.
     */
    private fun updateCurrentThumbnailRefs(
        documents: List<DocumentItem>,
        isCompleteLibrary: Boolean
    ) {
        val refsById = documents.associate { document -> document.id to document.thumbnailRef }
        if (!isCompleteLibrary) {
            currentThumbnailRefs.update { current -> current + refsById }
            return
        }
        currentThumbnailRefs.value = refsById
        val currentIds = refsById.keys
        _resolvedThumbnails.update { resolved ->
            resolved.filterKeys { id -> id in currentIds }
        }
        _inFlightThumbnails.update { inFlight ->
            inFlight.filter { request -> request.documentId in currentIds }.toSet()
        }
    }

    private fun logUiStateTiming(
        startedAt: Long,
        inputCount: Int,
        finalCount: Int,
        folderCount: Int,
        reminderCount: Int,
        queryActive: Boolean,
        quickFilterActive: Boolean,
        state: String
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("documents_ui_state_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                "inputCount" to PrivacySafeString.count(inputCount),
                "finalCount" to PrivacySafeString.count(finalCount),
                "folderCount" to PrivacySafeString.count(folderCount),
                "reminderCount" to PrivacySafeString.count(reminderCount),
                "queryActive" to PrivacySafeString.flag(queryActive),
                "quickFilterActive" to PrivacySafeString.flag(quickFilterActive),
                "state" to PrivacySafeString.safe(state)
            )
        )
    }

    private fun logRouteEvent(
        event: String,
        mode: DocumentsTopLevelMode,
        filterKey: String?,
        phase: String
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("documents_route_event"),
            PrivacyMetadata.of(
                "event" to PrivacySafeString.safe(event),
                "mode" to PrivacySafeString.safe(mode.name.lowercase()),
                "filter" to PrivacySafeString.safe(filterKey ?: "root"),
                "phase" to PrivacySafeString.safe(phase),
                "dispatcher" to PrivacySafeString.safe("ui")
            )
        )
    }

    private fun logCleanupPendingDraftsTiming(
        startedAt: Long,
        status: String,
        deletedCount: Int
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("pending_drafts_cleanup_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                "status" to PrivacySafeString.safe(status),
                "deletedCount" to PrivacySafeString.count(deletedCount)
            )
        )
    }
}

data class ThumbnailRequestKey(
    val documentId: Long,
    val ref: String
)

private const val PENDING_DRAFT_CLEANUP_AGE_MS = 24 * 60 * 60 * 1000L
private const val STARTUP_MAINTENANCE_DELAY_MS = 2_500L
private const val THUMBNAIL_RESOLVE_CONCURRENCY = 3
private const val MOVE_TARGET_FOLDER = "folder"
private const val MOVE_TARGET_UNFILED = "unfiled"
private const val MOVE_TARGET_SAME_NOOP = "same_target_noop"

private enum class MoveAnalyticsSource {
    Bulk,
    Single
}

private data class FilterInputs(
    val topLevelMode: DocumentsTopLevelMode,
    val folderFilter: FolderFilter,
    val categoryFilter: String?,
    val folders: List<FolderItem>,
    val quickFilter: QuickFilter?
)
private data class DocumentsSourceData(
    val documents: List<DocumentItem>,
    val reminders: List<DocumentReminder>,
    val thumbnails: Map<Long, ResolvedThumbnail>
)

private data class DocumentsUiStateEmission(
    val state: DocumentsUiState,
    val documents: List<DocumentItem>,
    val isCompleteLibrary: Boolean
)

private data class HomeRecentDocuments(
    val previewDocs: List<DocumentItem>,
    val recentDocs: List<DocumentItem>
)

private fun DocumentUiModel.withResolvedThumbnail(resolvedThumbnail: ResolvedThumbnail?): DocumentUiModel {
    if (resolvedThumbnail == null || resolvedThumbnail.ref != thumbnailRef) return this
    return copy(thumbnailUri = resolvedThumbnail.readablePath)
}

sealed class DocumentsEvent {
    data class DocumentsDeleted(val count: Int) : DocumentsEvent()
    data class RequestDeleteConfirmation(val ids: List<Long>) : DocumentsEvent()
    /** [folderName] is null when documents are moved to unfiled (no folder). UI maps null to [R.string.unfiled_documents]. */
    data class DocumentsMoved(val count: Int, val folderName: String?, val folderId: Long?) : DocumentsEvent()
    data class FolderDeleted(val documentCount: Int) : DocumentsEvent()
    data class ShowFolderOptions(val folder: FolderItem, val count: Int) : DocumentsEvent()
    object FolderRenamed : DocumentsEvent()
    data class FolderPinnedChanged(val pinned: Boolean) : DocumentsEvent()
    data class FolderCreated(val folder: FolderItem) : DocumentsEvent()
    data class FolderCreatedFromSearch(val folder: FolderItem) : DocumentsEvent()
    /** [messageRes] is a string resource ID – no hardcoded strings in ViewModel. */
    data class Error(@StringRes val messageRes: Int) : DocumentsEvent()

    data class NavigateToSignDocument(val documentId: Long) : DocumentsEvent()

    /** Route handles building the actual share intent via ShareManager. */
    data class ShareSelectedDocuments(val documents: List<DocumentItem>) : DocumentsEvent()
    data class FavoriteChanged(val isFavorite: Boolean) : DocumentsEvent()
    data object ReminderDeleted : DocumentsEvent()
}



enum class SortOrder {
    DATE_DESC,
    DATE_ASC,
    NAME_ASC,
    NAME_DESC,
    PAGE_COUNT_DESC
}
