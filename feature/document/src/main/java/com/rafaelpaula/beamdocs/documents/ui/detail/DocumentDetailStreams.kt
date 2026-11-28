package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.toDetailUiModel
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * The read side of the document detail workspace: the observed document and the flows the screen
 * subscribes to for the whole time it is open.
 *
 * [observeDocument] emits the document twice on purpose. The first emission is the plain document
 * with its active reminder, so the workspace can render immediately; the second carries the
 * enrichment, which needs IO. A new upstream emission cancels an in-flight enrichment, which is
 * what keeps a stale enrichment from landing on a newer document.
 *
 * **Dispatcher.** The enrichment runs on the provided IO dispatcher. The repositories own theirs.
 */
class DocumentDetailStreams @Inject constructor(
    private val repository: DocumentQueries,
    private val remindersRepository: DocumentRemindersRepository,
    private val enrichmentLoader: DocumentDetailEnrichmentLoader,
    private val settingsRepository: DocumentSettingsRepository,
    private val checkDocumentCreationCapacity: CheckDocumentCreationCapacityUseCase,
    private val folderCommands: DocumentDetailFolderCommands,
    private val dispatchers: CoroutineDispatchers,
    private val clock: Clock
) {

    val isProUnlocked: Flow<Boolean> = checkDocumentCreationCapacity.isProUnlockedFlow

    val scanCount: Flow<Int> = settingsRepository.scanCountFlow

    fun observeFolders(): Flow<List<FolderItem>> = folderCommands.observeFolders()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDocument(
        id: Long,
        resolveReadableThumbnail: Boolean
    ): Flow<DetailDocumentSnapshot> = combine(
        repository.getDocumentFlow(id, resolveReadableThumbnail = resolveReadableThumbnail),
        remindersRepository.observeDocumentReminders(id)
    ) { doc, reminders -> doc to reminders }
        .transformLatest { (doc, reminders) ->
            if (doc == null || !doc.isFileAvailable) {
                emit(DetailDocumentSnapshot.Unavailable)
                return@transformLatest
            }
            // A pending reminder belongs to a document still under review, and the review has to
            // see it to edit rather than duplicate it. Committed and pending never coexist for one
            // document, so this stays a single reminder either way.
            val activeReminder = reminders.minByOrNull { it.dueDate }
            emit(DetailDocumentSnapshot.Loaded(doc.toDetailUiModel(today = LocalDate.now(clock), reminder = activeReminder)))
            emit(
                DetailDocumentSnapshot.Enriched(
                    withContext(dispatchers.io) { enrich(doc, activeReminder) }
                )
            )
        }

    private suspend fun enrich(
        doc: DocumentItem,
        activeReminder: DocumentReminder?
    ): DocumentDetailUiModel {
        val enrichment = enrichmentLoader.load(doc)
        return doc.toDetailUiModel(
            today = LocalDate.now(clock),
            preferredFolderName = enrichment.preferredFolderName,
            preferredFolderId = enrichment.preferredFolderId,
            suggestedFolderId = enrichment.suggestedFolderId,
            proposedNewFolderCategoryKey = enrichment.proposedNewFolderCategoryKey,
            preferredFolderMemoryRuleId = enrichment.preferredFolderMemoryRuleId,
            learnedTitleProposal = enrichment.learnedTitleProposal,
            canAutoPrefillLearnedTitle = enrichment.canAutoPrefillLearnedTitle,
            hasCorrectionMemoryForIssuer = enrichment.hasCorrectionMemoryForIssuer,
            ignoredSmartFingerprintKeys = enrichment.ignoredSmartFingerprintKeys,
            acceptedSmartFingerprintKeys = enrichment.acceptedSmartFingerprintKeys,
            folderName = enrichment.folderName,
            ocrLayoutJson = enrichment.ocrLayoutJson,
            ocrPageLayout = enrichment.ocrPageLayout,
            dueDateCandidate = enrichment.dueDateCandidate,
            reminder = activeReminder,
            canCreateA4Copy = enrichment.canCreateA4Copy
        )
    }
}

/**
 * One state of the observed document. [Loaded] and [Enriched] carry the same document at different
 * completeness; the caller distinguishes them because only the first one is a new document arriving
 * on screen.
 */
sealed interface DetailDocumentSnapshot {

    /** The document is gone or its file is not readable. */
    data object Unavailable : DetailDocumentSnapshot

    data class Loaded(val document: DocumentDetailUiModel) : DetailDocumentSnapshot

    data class Enriched(val document: DocumentDetailUiModel) : DetailDocumentSnapshot
}
