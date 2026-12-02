package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.ui.list.home.toHomeLatestScan
import com.rafaelpaula.beamdocs.documents.ui.reminders.buildReminderUiModels
import com.rafaelpaula.beamdocs.documents.ui.reminders.reminderSummary
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.time.Clock
import java.time.LocalDate
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Start's preview, the state behind [DocumentsListStreams.home].
 *
 * **Lifetime.** The reads start with Start's first collection and then run for the rest of the
 * owning scope's life - the shared ViewModel's, as the library's prewarmed reads do. A change saved
 * while Start is away is therefore mapped at once, and when all reads after it finished before Start
 * comes back, Start's first content frame is that current state: no loading frame, no older content.
 *
 * **Thumbnail gate.** Only while Start collects the state does a mapping ask
 * [HomeStreamInputs.resolvePreviewThumbnails] for new thumbnails; the count is read right before
 * that call. Unobserved, a mapping uses the thumbnails already resolved and starts no decryption.
 * Once the library is prewarmed ([HomeStreamInputs.libraryOwnsThumbnailRefs]), its documents do not
 * reach `onEmission` either: the preview's refs reach the resolver only while Start collects, and
 * otherwise the prewarmed library's complete list owns them, so a late preview read cannot put back
 * an older ref and drop a resolve the visible list asked for. Before the prewarm (Start left before
 * its first reveal) nothing else records the refs, so the preview still feeds them. A card whose
 * thumbnail was not resolved asks for it itself once Start shows it.
 *
 * **Failure.** A failed read ends that read. Seen by Start, or before any result, it is the
 * screen-wide [DocumentsUiState.Error], as in the library. Unseen after a result, Start keeps that
 * last result. Either way the next time Start collects, the preview alone reads once more - the
 * library and the Retry counter are left alone - and a failure of that read is the error again, so
 * a broken read cannot loop. Leaving Start before that read has a result cancels it; the next return
 * starts it once more. Each Retry ([HomeStreamInputs.loadAttempts]) reads again from loading.
 */
internal class HomePreviewStream(
    private val repository: DocumentQueries,
    private val remindersRepository: DocumentRemindersRepository,
    private val dispatchers: CoroutineDispatchers,
    private val privacyLogger: PrivacyLogger,
    private val errorTracker: ErrorTracker,
    private val clock: Clock,
    private val inputs: HomeStreamInputs,
    private val onEmission: (documents: List<DocumentItem>, isCompleteLibrary: Boolean) -> Unit
) {
    private val state = MutableStateFlow<DocumentsUiState>(DocumentsUiState.Loading)

    /** Start's collectors of [state]: the thumbnail gate and the restart after a failure read it. */
    private val collectors: StateFlow<Int> = state.subscriptionCount

    /** Starts the reads in [scope] once Start first collects the returned state. */
    fun launchIn(scope: CoroutineScope): StateFlow<DocumentsUiState> {
        scope.launch {
            collectors.first { it > 0 }
            inputs.loadAttempts.collectLatest { attempt -> read(attempt) }
        }
        return state.asStateFlow()
    }

    private suspend fun read(attempt: Int) {
        // A Retry starts from loading, so the error does not stay up while Start is read again.
        if (attempt != 0) state.value = DocumentsUiState.Loading
        var hasResult = false
        var isRestart = false
        while (true) {
            when (val end = readOnce(abandonIfLeftBeforeResult = isRestart) { hasResult = true }) {
                ReadEnd.Completed -> return
                ReadEnd.Abandoned -> Unit
                is ReadEnd.Failed -> {
                    privacyLogger.error(SafeErrorCode.of("documents_home_observe_failed"))
                    errorTracker.logNonFatal(end.cause, "documents_home_load_failed")
                    val seen = collectors.value > 0
                    if (seen || !hasResult) state.value = DocumentsUiState.Error(R.string.error_load_failed)
                    if (seen) collectors.first { it == 0 }
                }
            }
            collectors.first { it > 0 }
            isRestart = true
        }
    }

    private suspend fun readOnce(abandonIfLeftBeforeResult: Boolean, onResult: () -> Unit): ReadEnd =
        coroutineScope {
            val delivered = MutableStateFlow(false)
            var failure: Throwable? = null
            var abandoned = false
            val reading = launch {
                states().catch { cause -> failure = cause }.collect { value ->
                    state.value = value
                    delivered.value = true
                    onResult()
                }
            }
            val watch = if (abandonIfLeftBeforeResult) {
                launch {
                    combine(collectors, delivered) { count, done -> done || count == 0 }.first { it }
                    if (!delivered.value) {
                        abandoned = true
                        reading.cancel()
                    }
                }
            } else {
                null
            }
            reading.join()
            watch?.cancel()
            val cause = failure
            when {
                abandoned -> ReadEnd.Abandoned
                cause != null -> ReadEnd.Failed(cause)
                else -> ReadEnd.Completed
            }
        }

    private fun states(): Flow<DocumentsUiState> {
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
            // The gate: read right before the request, so an unobserved preview starts no decryption.
            val previewThumbnails = if (collectors.value > 0) {
                inputs.resolvePreviewThumbnails(docs) ?: thumbnailMap
            } else {
                thumbnailMap
            }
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
            privacyLogger.logUiStateTiming(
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
                // Unobserved, the prewarmed library owns the resolver's refs (see the class KDoc).
                if (collectors.value > 0 || !inputs.libraryOwnsThumbnailRefs()) {
                    onEmission(emission.documents, emission.isCompleteLibrary)
                }
            }
            .map { emission ->
                emission.state
            }
    }

    private sealed interface ReadEnd {
        data object Completed : ReadEnd
        data object Abandoned : ReadEnd
        data class Failed(val cause: Throwable) : ReadEnd
    }
}
