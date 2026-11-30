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
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.ui.list.home.toHomeLatestScan
import com.rafaelpaula.beamdocs.documents.ui.reminders.buildReminderUiModels
import com.rafaelpaula.beamdocs.documents.ui.reminders.reminderSummary
import java.time.Clock
import java.time.LocalDate
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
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
    private val repository: DocumentQueries,
    private val remindersRepository: DocumentRemindersRepository,
    private val stringResourceProvider: StringResourceProvider,
    private val dispatchers: CoroutineDispatchers,
    private val dateContextSource: DocumentListDateContextSource,
    private val privacyLogger: PrivacyLogger,
    private val errorTracker: ErrorTracker,
    private val clock: Clock
) {

    fun dateContexts(refreshRequests: Flow<Unit>): Flow<DocumentListDateContext> =
        dateContextSource.contexts(refreshRequests)

    /**
     * A read failure ends the read and stays on screen as the screen-wide [DocumentsUiState.Error];
     * each new [DocumentsListStreamInputs.loadAttempts] value (Retry) reads again from loading.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun library(
        scope: CoroutineScope,
        inputs: DocumentsListStreamInputs,
        onEmission: (documents: List<DocumentItem>, isCompleteLibrary: Boolean) -> Unit
    ): StateFlow<DocumentsUiState> =
        inputs.loadAttempts.flatMapLatest { attempt -> libraryStates(inputs, onEmission).afterRetry(attempt) }
            .stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = DocumentsUiState.Loading
            )

    @OptIn(FlowPreview::class)
    private fun libraryStates(
        inputs: DocumentsListStreamInputs,
        onEmission: (documents: List<DocumentItem>, isCompleteLibrary: Boolean) -> Unit
    ): Flow<DocumentsUiState> {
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
            val startedAt = TimeSource.Monotonic.markNow()
            val filter = filters.folderFilter
            val identity = DocumentsResultIdentity.Library(
                topLevelMode = filters.topLevelMode,
                folder = folderIdentityOf(filter),
                quickFilter = activeQuickFilter,
                categoryFilter = catFilter,
                searchQuery = query,
                sortOrder = order
            )
            val sortedDocs = docs.sortedFor(order)

            val mapped = sortedDocs.toListUiModels(folderNamesById, thumbnailMap)
            val allReminderUiModels = buildReminderUiModels(
                reminders = reminders,
                documents = mapped,
                today = LocalDate.now(clock),
                includeMissingDocuments = true
            )

            val nowMillis = clock.millis()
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
                DocumentsUiState.Empty(identity)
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
                    reminderDocumentsById = mapped.associateBy { it.id },
                    identity = identity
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
                    is DocumentsUiState.Empty -> "empty"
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
            }
    }

    /**
     * Start stays [DocumentsUiState.Loading] until every source has delivered a real read, so an
     * unread folder list or an initial placeholder never renders as an empty library.
     * [HomeStreamInputs.folders] must therefore emit only folders that were actually read.
     *
     * [HomeStreamInputs.resolvePreviewThumbnails] runs before each mapping and may hold it briefly
     * so the preview is emitted with its thumbnails; it returns a newer map than
     * [HomeStreamInputs.thumbnails] has delivered, or `null`. A failure and Retry behave as in
     * [library].
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun home(
        scope: CoroutineScope,
        inputs: HomeStreamInputs,
        onEmission: (documents: List<DocumentItem>, isCompleteLibrary: Boolean) -> Unit
    ): StateFlow<DocumentsUiState> =
        inputs.loadAttempts.flatMapLatest { attempt -> homeStates(inputs, onEmission).afterRetry(attempt) }
            .stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = DocumentsUiState.Loading
            )

    private fun homeStates(
        inputs: HomeStreamInputs,
        onEmission: (documents: List<DocumentItem>, isCompleteLibrary: Boolean) -> Unit
    ): Flow<DocumentsUiState> {
        val homeRecentDocuments = combine(
            repository.getRecentDocuments(HOME_RECENT_PREVIEW_LIMIT),
            repository.getRecentDocuments(RECENT_LIMIT),
            inputs.dateContext
        ) { previewDocs, recentDocs, context ->
            HomeRecentDocuments(previewDocs = previewDocs, recentDocs = recentDocs, dateContext = context)
        }

        // Whole-library reads for the bento: the preview above is bounded, so a count or the newest
        // scan taken from it would be wrong as soon as the library is longer than the preview.
        val libraryFacts = combine(
            repository.getDocumentCount(),
            repository.observeUnfiledCount(),
            repository.observeLatestScan()
        ) { documentCount, unfiledCount, latestScan ->
            HomeLibraryFacts(documentCount = documentCount, unfiledCount = unfiledCount, latestScan = latestScan)
        }

        return combine(
            homeRecentDocuments,
            libraryFacts,
            remindersRepository.observeCommittedReminders(),
            inputs.thumbnails,
            inputs.folders
        ) { homeRecent: HomeRecentDocuments,
            facts: HomeLibraryFacts,
            reminders: List<DocumentReminder>,
            thumbnailMap: Map<Long, ResolvedThumbnail>,
            folderList: List<FolderItem> ->
            val docs = homeRecent.previewDocs
            val previewThumbnails = inputs.resolvePreviewThumbnails(docs) ?: thumbnailMap
            val startedAt = TimeSource.Monotonic.markNow()
            val folderNamesById = folderList.associate { folder -> folder.id to folder.name }
            val mapped = docs.toListUiModels(folderNamesById, previewThumbnails)
            val allReminderUiModels = buildReminderUiModels(
                reminders = reminders,
                documents = mapped,
                today = LocalDate.now(clock),
                includeMissingDocuments = true
            )
            val nowMillis = clock.millis()
            val documentCount = facts.documentCount
            val state = if (documentCount == 0 && folderList.isEmpty() && allReminderUiModels.isEmpty()) {
                DocumentsUiState.Empty(DocumentsResultIdentity.HomePreview)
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
                        unfiled = facts.unfiledCount,
                        recent = homeRecent.recentDocs.size,
                        thisMonth = applyQuickFilter(mapped, QuickFilter.ThisMonth, nowMillis).size,
                        receipts = applyQuickFilter(mapped, QuickFilter.Receipts, nowMillis).size,
                        invoices = applyQuickFilter(mapped, QuickFilter.Invoices, nowMillis).size
                    ),
                    reminderSummary = reminderSummary(allReminderUiModels),
                    allReminders = allReminderUiModels,
                    homeLatestScan = facts.latestScan?.toHomeLatestScan(
                        preview = mapped,
                        dateContext = homeRecent.dateContext
                    ),
                    identity = DocumentsResultIdentity.HomePreview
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
                    is DocumentsUiState.Empty -> "home_empty"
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
            }
    }

    /** A Retry starts from loading, so the error does not stay up while the library is read again. */
    private fun Flow<DocumentsUiState>.afterRetry(attempt: Int): Flow<DocumentsUiState> =
        if (attempt == 0) this else onStart { emit(DocumentsUiState.Loading) }

    private fun logUiStateTiming(
        startedAt: TimeMark,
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
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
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
