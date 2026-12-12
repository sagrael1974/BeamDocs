package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.DeleteDocumentReminderUseCase
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentMaintenance
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.folders.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.folders.domain.usecase.FolderCommands
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * The in-memory wiring of [DocumentsViewModel] shared by the ViewModel tests of this package.
 * The action and stream classes are real; the repositories, schedulers, string
 * provider and settings below are fakes. [analytics] is shared by the ViewModel and its folder
 * actions, as the `@Singleton` tracker is in the app, so a mock sees both streams.
 */
internal fun createDocumentsViewModel(
    dispatcher: TestDispatcher,
    repository: FakeDocumentsRepository,
    remindersRepository: FakeDocumentRemindersRepository = FakeDocumentRemindersRepository(),
    foldersRepository: FoldersRepository = FakeFoldersRepository(),
    analytics: AnalyticsTracker = AnalyticsTracker()
): DocumentsViewModel {
    return DocumentsViewModel(
        repository = repository,
        listStreams = DocumentsListStreams(
            repository = repository,
            remindersRepository = remindersRepository,
            stringResourceProvider = FakeStringResourceProvider(),
            dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher),
            dateContextSource = DocumentListDateContextSource(
                systemTimeChanges = { emptyFlow() },
                clock = java.time.Clock.fixed(java.time.Instant.parse("2026-09-15T10:00:00Z"), java.time.ZoneOffset.UTC)
            ),
            privacyLogger = PrivacyLogger(),
            errorTracker = ErrorTracker(PrivacyLogger()),
            clock = SystemDefaultZoneClock
        ),
        documentActions = DocumentsDocumentActions(
            documentCommands = repository,
            documentQueries = repository,
            deleteDocument = DeleteDocumentUseCase(repository, repository, FakeOcrScheduler()),
            deleteDocumentReminder = DeleteDocumentReminderUseCase(
                remindersRepository = remindersRepository,
                reminderScheduler = FakeReminderScheduler()
            ),
            errorTracker = ErrorTracker(PrivacyLogger())
        ),
        folderActions = DocumentsFolderActions(
            folderCommands = FolderCommands(
                foldersRepository = foldersRepository,
                documentCommands = repository,
                documentQueries = repository
            ),
            analytics = analytics,
            errorTracker = ErrorTracker(PrivacyLogger()),
            clock = SystemDefaultZoneClock
        ),
        telemetry = DocumentsListTelemetry(PrivacyLogger()),
        settingsRepository = FakeDocumentSettingsRepository(),
        analytics = analytics
    )
}

internal fun viewModelTestDocument(
    id: Long,
    thumbnailRef: String?,
    folderId: Long? = null,
    isFavorite: Boolean = false
): DocumentItem =
    DocumentItem(
        id = id,
        fileName = "Document $id.pdf",
        fileUri = "secure/document-$id.bdpdf",
        thumbnailUri = null,
        thumbnailRef = thumbnailRef,
        createdAt = id,
        pageCount = 1,
        folderId = folderId,
        isFavorite = isFavorite
    )

internal class FakeDocumentsRepository(
    initialDocuments: List<DocumentItem>,
    var recentDocumentsFailure: Throwable? = null
) : DocumentQueries, DocumentCommands, DocumentMaintenance, DocumentDeletion {
    val documents = MutableStateFlow(initialDocuments)
    private val pendingResolves = mutableMapOf<String, CompletableDeferred<String?>>()
    val recentDocumentLimits = mutableListOf<Int>()
    var getDocumentsCallCount = 0
        private set
    var resolveCallCount = 0
        private set
    val resolveRequests = mutableListOf<String>()
    /** Startup maintenance calls; the list never makes them (F4). */
    var expiredDraftSelectionCallCount = 0
        private set
    var expiredCacheCleanupCallCount = 0
        private set

    /** Replaces [documents] as the library read when set, e.g. a read that fails on demand. */
    var librarySource: Flow<List<DocumentItem>>? = null

    override fun getDocuments(): Flow<List<DocumentItem>> {
        getDocumentsCallCount += 1
        return librarySource ?: documents
    }

    override fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> {
        recentDocumentLimits += limit
        recentDocumentsFailure?.let { failure -> return flow { throw failure } }
        recentSource?.let { source -> return source.map { it.take(limit) } }
        // As the DAO: committed documents only. The list order stands for the date added unless
        // [recentByDateAdded] sorts it as the query does.
        return documents.map { list ->
            val committed = list.filterNot { it.isPending }
            (if (recentByDateAdded) committed.sortedByDescending { it.createdAt } else committed).take(limit)
        }
    }

    /** Replaces the recent reads when set, so a test can hold Start's preview behind the library. */
    var recentSource: Flow<List<DocumentItem>>? = null

    /** Sorts the recent reads by date added, newest first, as `ORDER BY createdAt DESC` does. */
    var recentByDateAdded = false

    /** As the DAO's count: follows [documents] and leaves pending documents out. */
    override fun getDocumentCount(): Flow<Int> = documents.map { list -> list.count { !it.isPending } }

    /** Replaces the unfiled-count read when set, so a test can hold or fail it. */
    var unfiledCountSource: Flow<Int>? = null

    /** Replaces the latest-scan read when set, so a test can hold or fail it. */
    var latestScanSource: Flow<LatestScanSummary?>? = null

    override fun observeUnfiledCount(): Flow<Int> =
        unfiledCountSource ?: documents.map { list -> list.count { !it.isPending && it.folderId == null } }

    override fun observeLatestScan(): Flow<LatestScanSummary?> =
        latestScanSource ?: documents.map { list ->
            list.filter { !it.isPending && it.sourceType == SOURCE_TYPE_SCAN }
                .maxWithOrNull(compareBy<DocumentItem>({ it.createdAt }, { it.id }))
                ?.let { scan ->
                    LatestScanSummary(
                        id = scan.id,
                        fileName = scan.fileName,
                        folderId = scan.folderId,
                        folderName = null,
                        createdAt = scan.createdAt,
                        pageCount = scan.pageCount,
                        nameSource = scan.nameSource
                    )
                }
        }

    override suspend fun getDocument(id: Long): DocumentItem? = documents.value.firstOrNull { it.id == id }
    override fun getDocumentFlow(id: Long, resolveReadableThumbnail: Boolean): Flow<DocumentItem?> = emptyFlow()
    override suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? {
        resolveCallCount += 1
        val ref = requireNotNull(thumbnailRef)
        resolveRequests += ref
        val pending = pendingResolves[ref]
            ?.takeUnless { it.isCompleted }
            ?: CompletableDeferred<String?>().also { pendingResolves[ref] = it }
        return pending.await()
    }

    fun completeResolve(ref: String, readablePath: String?) {
        val pending = pendingResolves[ref]
        if (pending == null || pending.isCompleted) {
            pendingResolves[ref] = CompletableDeferred<String?>().apply { complete(readablePath) }
        } else {
            pending.complete(readablePath)
        }
    }

    override suspend fun renameDocument(id: Long, newName: String) = Unit
    override suspend fun renameDocumentWithNameSource(
        id: Long,
        newName: String,
        nameSource: DocumentNameSource
    ) = Unit
    override suspend fun deleteDocument(id: Long) = Unit
    override suspend fun deleteDocuments(ids: Collection<Long>) = Unit
    override suspend fun getExpiredPendingDraftIds(cutoffMillis: Long): List<Long> {
        expiredDraftSelectionCallCount += 1
        return emptyList()
    }
    override suspend fun deleteExpiredPendingDraft(id: Long, cutoffMillis: Long): Boolean {
        val draft = documents.value.firstOrNull { it.id == id && it.isPending } ?: return false
        documents.value = documents.value - draft
        return true
    }
    override suspend fun cleanupExpiredCaches() {
        expiredCacheCleanupCallCount += 1
    }
    /** When set, the next moves throw it, as a failing database write would. */
    var moveFailure: Throwable? = null

    override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?) {
        moveFailure?.let { throw it }
        documents.value = documents.value.map { document ->
            if (document.id in ids) {
                document.copy(folderId = folderId)
            } else {
                document
            }
        }
    }
    override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean) = Unit
    override suspend fun updateFavorite(id: Long, isFavorite: Boolean) {
        documents.value = documents.value.map { document ->
            if (document.id == id) {
                document.copy(isFavorite = isFavorite)
            } else {
                document
            }
        }
    }
    /** Answers the folder count lookup when set (the folder library fake); 0 otherwise. */
    var folderCountSource: (suspend (Long) -> Int)? = null

    override suspend fun getDocumentCountByFolder(folderId: Long): Int = folderCountSource?.invoke(folderId) ?: 0
    override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?) = Unit

    override suspend fun updateManualDocumentType(id: Long, documentType: DocumentType) = Unit

    override suspend fun getDocumentSnapshot(id: Long, resolveReadableThumbnail: Boolean): DocumentItem? =
        getDocument(id)
}

internal class FakeDocumentRemindersRepository(
    initialReminders: List<DocumentReminder> = emptyList()
) : DocumentRemindersRepository {
    /** The committed reminders; a test changes them directly, as a saved write would. */
    val reminders = MutableStateFlow(initialReminders)
    override fun observeCommittedReminders(): Flow<List<DocumentReminder>> = reminders
    override suspend fun getCommittedReminders(): List<DocumentReminder> = emptyList()
    override fun observeDocumentReminders(documentId: Long): Flow<List<DocumentReminder>> = emptyFlow()
    override suspend fun getDocumentReminders(documentId: Long): List<DocumentReminder> = emptyList()
    override suspend fun getReminder(reminderId: String): DocumentReminder? = null
    override suspend fun upsertReminder(reminder: DocumentReminder): List<String> = emptyList()
    override suspend fun commitPendingReminders(documentId: Long) = Unit
    /** The ids [deleteReminder] was asked to delete, in order (recorded before a failure is thrown). */
    val deletedReminderIds = mutableListOf<String>()

    /** When set, the next deletes throw it before writing anything, as a failing database write would. */
    var deleteFailure: Throwable? = null

    /** Records the id, then removes that reminder from [reminders], so the stream emits the remaining ones. */
    override suspend fun deleteReminder(reminderId: String) {
        deletedReminderIds += reminderId
        deleteFailure?.let { throw it }
        reminders.value = reminders.value.filterNot { it.reminderId == reminderId }
    }
}

internal class FakeFoldersRepository(
    private val folders: Flow<List<FolderItem>> = MutableStateFlow(emptyList()),
    /** What a read-back by id finds; a created folder always gets id 1. */
    private val foldersById: Map<Long, FolderItem> = emptyMap()
) : FoldersRepository {
    override fun getFolders(): Flow<List<FolderItem>> = folders
    override suspend fun createFolder(name: String): Long = 1L
    override suspend fun deleteFolder(id: Long) = Unit
    override suspend fun deleteFolderKeepingDocuments(id: Long) = Unit
    override suspend fun renameFolder(id: Long, newName: String) = Unit
    override suspend fun setFolderPinned(folderId: Long, pinned: Boolean) = Unit
    override suspend fun getFolderById(id: Long): FolderItem? = foldersById[id]
    override suspend fun recordFolderPreference(category: String?, folderId: Long?) = Unit
    override suspend fun getPreferredFolderForCategory(category: String): FolderItem? = null
}

internal class FakeDocumentSettingsRepository : DocumentSettingsRepository {
    override val scanCountFlow = MutableStateFlow(0)
    override suspend fun incrementScanCount() = Unit
    override suspend fun getIgnoredSmartSuggestionKeys(documentId: Long): Set<String> = emptySet()
    override suspend fun getAcceptedSmartSuggestionKeys(documentId: Long): Set<String> = emptySet()
    override suspend fun recordSmartSuggestionIgnored(documentId: Long, fingerprintKey: String) = Unit
    override suspend fun recordSmartSuggestionAccepted(documentId: Long, fingerprintKey: String) = Unit
}

internal class FakeStringResourceProvider : StringResourceProvider {
    override fun getString(resId: Int): String = resId.toString()
    override fun getString(resId: Int, vararg formatArgs: Any): String = resId.toString()
}

internal class FakeOcrScheduler : OcrScheduler {
    override fun enqueue(documentId: Long) = Unit
    override fun cancel(documentId: Long) = Unit
}

internal class FakeReminderScheduler : ReminderScheduler {
    override fun schedule(reminder: DocumentReminder) = Unit
    override fun cancel(reminderId: String) = Unit
}

/**
 * Cancels the real `viewModelScope` when the test ends. Start's preview reads for the ViewModel's
 * whole life once collected, and its date context waits for midnight, so without this the test
 * scheduler never runs idle and the test hangs.
 */
internal fun TestScope.endWithTest(viewModel: DocumentsViewModel): DocumentsViewModel {
    backgroundScope.coroutineContext.job.invokeOnCompletion { viewModel.viewModelScope.cancel() }
    return viewModel
}

/** One delivered event with the list state its collector saw at the moment it arrived. */
internal data class DeliveredEvent(
    val event: DocumentsEvent,
    val selection: Set<Long>,
    val filter: FolderFilter
)

/**
 * Collects [DocumentsViewModel.events] on an unconfined dispatcher, so the collector runs inside
 * the emitting call. Each record therefore shows the state at emission, not the state after the
 * action has finished, which is what makes "announced before the selection is cleared" testable.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.recordDeliveredEvents(viewModel: DocumentsViewModel): List<DeliveredEvent> {
    val delivered = mutableListOf<DeliveredEvent>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        viewModel.events.collect { event ->
            delivered += DeliveredEvent(
                event = event,
                selection = viewModel.selectedDocumentIds.value,
                filter = viewModel.currentFilter.value
            )
        }
    }
    return delivered
}
