package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.ui.reminders.buildReminderUiModels
import com.rafaelpaula.beamdocs.documents.ui.reminders.reminderSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Read side of the documents list. Owns the two state pipelines the screen renders —
 * the full library ([library]) and the home dashboard ([home]) — together with their
 * mapping, filtering and timing telemetry.
 *
 * Every mapper runs on the provided default dispatcher; the ViewModel does not pick it.
 */
class DocumentsListStreams @Inject constructor(
    private val repository: DocumentsRepository,
    private val remindersRepository: DocumentRemindersRepository,
    private val stringResourceProvider: StringResourceProvider,
    private val dispatchers: CoroutineDispatchers,
    private val dateContextSource: DocumentListDateContextSource,
    private val privacyLogger: PrivacyLogger,
    private val errorTracker: ErrorTracker
) {

    fun dateContexts(refreshRequests: Flow<Unit>): Flow<DocumentListDateContext> =
        dateContextSource.contexts(refreshRequests)

    @OptIn(FlowPreview::class)
    fun library(
        scope: CoroutineScope,
        inputs: DocumentsListStreamInputs,
        onEmission: (documents: List<DocumentItem>, isCompleteLibrary: Boolean) -> Unit
    ): StateFlow<DocumentsUiState> {
        val filterInputs = combine(
            inputs.topLevelMode,
            inputs.folderFilter,
            inputs.categoryFilter,
            inputs.folders,
            inputs.quickFilter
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
        val documentsSource: Flow<DocumentsSourceData> = flow {
            emitAll(
                combine(
                    repository.getDocuments(),
                    remindersRepository.observeCommittedReminders(),
                    inputs.thumbnails
                ) { docs: List<DocumentItem>,
                    reminders: List<DocumentReminder>,
                    thumbnailMap: Map<Long, ResolvedThumbnail> ->
                    DocumentsSourceData(documents = docs, reminders = reminders, thumbnails = thumbnailMap)
                }
            )
        }

        return combine(
            inputs.searchQuery.debounce(300),
            inputs.sortOrder,
            filterInputs,
            documentsSource,
            inputs.dateContext
        ) { query: String,
            order: SortOrder,
            filters: FilterInputs,
            source: DocumentsSourceData,
            dateContext: DocumentListDateContext ->
            val catFilter = filters.categoryFilter
            val folderList = filters.folders
            val folderNamesById = folderList.associate { folder -> folder.id to folder.name }
            val activeQuickFilter = filters.quickFilter
            val docs = source.documents
            val reminders = source.reminders
            val thumbnailMap = source.thumbnails
            val startedAt = System.currentTimeMillis()
            val filter = filters.folderFilter
            val sortedDocs = docs.sortedFor(order)

            val mapped = sortedDocs.toListUiModels(folderNamesById, thumbnailMap)
            val allReminderUiModels = buildReminderUiModels(
                reminders = reminders,
                documents = mapped,
                includeMissingDocuments = true
            )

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
                    listItems = buildDocumentListItems(
                        documents = finalDocs,
                        grouping = documentListGrouping(order, activeQuickFilter),
                        dateContext = dateContext
                    ),
                    homeViewCounts = homeViewCounts,
                    reminderSummary = reminderSummary(allReminderUiModels),
                    allReminders = allReminderUiModels,
                    reminderDocumentsById = mapped.associateBy { it.id }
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
                onEmission(emission.documents, emission.isCompleteLibrary)
            }
            .map { emission ->
                emission.state
            }
            .catch { e ->
                privacyLogger.error(SafeErrorCode.of("documents_observe_failed"))
                errorTracker.logNonFatal(e, "documents_load_failed")
                emit(DocumentsUiState.Error(R.string.error_load_failed))
            }.stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = DocumentsUiState.Loading
            )
    }

    /**
     * Start stays [DocumentsUiState.Loading] until every source has delivered a real read, so an
     * unread folder list or an initial placeholder never renders as an empty library. [folders]
     * must therefore emit only folders that were actually read.
     *
     * [resolvePreviewThumbnails] runs before each mapping and may hold it briefly so the preview is
     * emitted with its thumbnails; it returns a newer map than [thumbnails] has delivered, or `null`.
     */
    fun home(
        scope: CoroutineScope,
        folders: Flow<List<FolderItem>>,
        thumbnails: Flow<Map<Long, ResolvedThumbnail>>,
        dateContext: Flow<DocumentListDateContext>,
        resolvePreviewThumbnails: suspend (List<DocumentItem>) -> Map<Long, ResolvedThumbnail>?,
        onEmission: (documents: List<DocumentItem>, isCompleteLibrary: Boolean) -> Unit
    ): StateFlow<DocumentsUiState> {
        val homeRecentDocuments = combine(
            repository.getRecentDocuments(HOME_RECENT_PREVIEW_LIMIT),
            repository.getRecentDocuments(RECENT_LIMIT),
            dateContext
        ) { previewDocs, recentDocs, context ->
            HomeRecentDocuments(previewDocs = previewDocs, recentDocs = recentDocs, dateContext = context)
        }

        return combine(
            homeRecentDocuments,
            repository.getDocumentCount(),
            remindersRepository.observeCommittedReminders(),
            thumbnails,
            folders
        ) { homeRecent: HomeRecentDocuments,
            documentCount: Int,
            reminders: List<DocumentReminder>,
            thumbnailMap: Map<Long, ResolvedThumbnail>,
            folderList: List<FolderItem> ->
            val docs = homeRecent.previewDocs
            val previewThumbnails = resolvePreviewThumbnails(docs) ?: thumbnailMap
            val startedAt = System.currentTimeMillis()
            val folderNamesById = folderList.associate { folder -> folder.id to folder.name }
            val mapped = docs.toListUiModels(folderNamesById, previewThumbnails)
            val allReminderUiModels = buildReminderUiModels(
                reminders = reminders,
                documents = mapped,
                includeMissingDocuments = true
            )
            val nowMillis = System.currentTimeMillis()
            val state = if (documentCount == 0 && folderList.isEmpty() && allReminderUiModels.isEmpty()) {
                DocumentsUiState.Empty
            } else {
                DocumentsUiState.Success(
                    documents = mapped,
                    // Start previews the newest documents, so it is always grouped by day added.
                    listItems = buildDocumentListItems(
                        documents = mapped,
                        grouping = DocumentListGrouping.DateAdded,
                        dateContext = homeRecent.dateContext
                    ),
                    homeViewCounts = HomeViewCounts(
                        all = documentCount,
                        unfiled = applyQuickFilter(mapped, QuickFilter.Unfiled, nowMillis).size,
                        recent = homeRecent.recentDocs.size,
                        thisMonth = applyQuickFilter(mapped, QuickFilter.ThisMonth, nowMillis).size,
                        receipts = applyQuickFilter(mapped, QuickFilter.Receipts, nowMillis).size,
                        invoices = applyQuickFilter(mapped, QuickFilter.Invoices, nowMillis).size
                    ),
                    reminderSummary = reminderSummary(allReminderUiModels),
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
                onEmission(emission.documents, emission.isCompleteLibrary)
            }
            .map { emission ->
                emission.state
            }
            .catch { e ->
                privacyLogger.error(SafeErrorCode.of("documents_home_observe_failed"))
                errorTracker.logNonFatal(e, "documents_home_load_failed")
                emit(DocumentsUiState.Error(R.string.error_load_failed))
            }.stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = DocumentsUiState.Loading
            )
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
}

/**
 * The list state the ViewModel owns and [DocumentsListStreams.library] reads.
 * Passed as one object so the stream entry point stays inside the parameter budget.
 */
class DocumentsListStreamInputs(
    val searchQuery: Flow<String>,
    val sortOrder: Flow<SortOrder>,
    val topLevelMode: Flow<DocumentsTopLevelMode>,
    val folderFilter: Flow<FolderFilter>,
    val categoryFilter: Flow<String?>,
    val quickFilter: Flow<QuickFilter?>,
    val folders: Flow<List<FolderItem>>,
    val thumbnails: Flow<Map<Long, ResolvedThumbnail>>,
    val dateContext: Flow<DocumentListDateContext>
)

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
    val recentDocs: List<DocumentItem>,
    val dateContext: DocumentListDateContext
)
