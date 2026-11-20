package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreArtifacts
import com.rafaelpaula.beamdocs.backup.data.BdbakRestorePlanResult
import com.rafaelpaula.beamdocs.backup.data.BdbakRestorePlanner
import com.rafaelpaula.beamdocs.backup.data.BdbakRestorePreparer
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStagedRestoreEntry
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceReminder
import com.rafaelpaula.beamdocs.backup.data.PreparedRestoreDocument
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignaturePng
import com.rafaelpaula.beamdocs.backup.data.SavedSignatureImageDecoder
import com.rafaelpaula.beamdocs.backup.data.RestoreFollowUpScheduler
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.file.EncryptedDocumentPayloadStore
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.core.file.FileNamingUtils
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Commits a staged `.bdbak` archive as one workspace.
 *
 * **One intent for the whole restore (S0-c4b).** Every artifact of every document — current PDF,
 * thumbnail and, for an edited document, its source PDF, signature snapshot and elements payload —
 * is reserved, written and closed under a single [DocumentArtifactCommitter.commitArtifacts] intent,
 * and the folders, documents and reminders are written inside that intent's committing transaction.
 * So the archive lands whole or not at all, including after a process death: either the transaction
 * wrote everything and closed the intent, or recovery takes back the complete set of reserved refs.
 *
 * **Refused before anything is reserved.** [BdbakRestorePlanner] groups the archive and refuses a
 * revision-aware archive whose entries do not add up; [BdbakRestorePreparer] validates every PDF and
 * every elements payload against its archived binding. Only then is a ref minted.
 *
 * **The staged payload is the source.** The archive entry is already a plaintext file on disk and a
 * committed row owns a ref rather than a path, so the committer copies straight from the staging
 * file under a fresh storage key. Signature and elements payloads are encrypted under theirs inside
 * the commit; the payload is re-encoded there for the source and snapshot refs just minted.
 *
 * **Who owns which file.** On success the committer deletes the file sources it adopted. On a
 * declined row, a failure or a cancellation it deletes nothing, and this class cleans up instead:
 * the thumbnails it generated explicitly, the staged payloads through the `finally` that runs on
 * every path. Both deletions are idempotent.
 *
 * **ADR-2, restore branch:** restore mints fresh refs and never resurrects a `DELETED` one. An
 * archive carries files, not registry rows, so there is no ref to re-verify.
 */
class CommitBdbakRestoreUseCase internal constructor(
    private val documentsRepository: DocumentQueries,
    private val restoredWorkspaceRepository: RestoredWorkspaceRepository,
    documentStore: SecureDocumentStore,
    private val committer: DocumentArtifactCommitter,
    private val followUps: RestoreFollowUpScheduler,
    private val writePayload: (storageKey: String, kind: EncryptedPayloadKind, bytes: ByteArray) -> Boolean,
    private val dispatchers: CoroutineDispatchers
) {
    @Inject
    constructor(
        documentsRepository: DocumentQueries,
        restoredWorkspaceRepository: RestoredWorkspaceRepository,
        documentStore: SecureDocumentStore,
        committer: DocumentArtifactCommitter,
        followUps: RestoreFollowUpScheduler,
        payloads: EncryptedDocumentPayloadStore,
        dispatchers: CoroutineDispatchers
    ) : this(documentsRepository, restoredWorkspaceRepository, documentStore, committer, followUps, payloads::write, dispatchers)

    private val preparer = BdbakRestorePreparer(documentStore)

    /**
     * [signatureDecoder] proves an archived saved signature decodes while planning (BK2c). The
     * signature itself is not written here: a committed result hands the validated bytes to the
     * caller, which writes them only after this commit succeeded and wipes them.
     */
    internal suspend operator fun invoke(
        stagedRestore: BdbakRestoreStageResult.Success,
        signatureDecoder: SavedSignatureImageDecoder
    ): BdbakRestoreCommitResult =
        withContext(dispatchers.io) {
            val documentCount = stagedRestore.documentEntries.size
            val prepared = mutableListOf<PreparedRestoreDocument>()
            var plannedSignature: BdbakSavedSignaturePng? = null
            var signatureHandedOver = false
            try {
                val plan = when (val planned = BdbakRestorePlanner.plan(stagedRestore, signatureDecoder)) {
                    is BdbakRestorePlanResult.Ready -> planned
                    BdbakRestorePlanResult.Invalid -> return@withContext BdbakRestoreCommitResult(
                        restored = 0,
                        failed = documentCount,
                        invalidArchive = true
                    )
                }
                plannedSignature = plan.savedSignature
                val existingNames = documentsRepository.getDocuments()
                    .first()
                    .map { it.fileName }
                    .toMutableSet()
                plan.documents.forEach { document ->
                    val fileName = BdbakRestoreCommitNamePolicy.uniqueRestoredName(
                        entry = document.current,
                        existingNames = existingNames,
                        requestedTitle = document.workspace?.title
                    )
                    val result = preparer.prepare(
                        document = document,
                        fileName = fileName,
                        createdAt = document.workspace?.createdAt ?: document.current.manifestEntry.createdAt
                    )
                    if (result == null) {
                        preparer.discardThumbnails(prepared)
                        return@withContext BdbakRestoreCommitResult(restored = 0, failed = documentCount)
                    }
                    prepared += result
                    existingNames += fileName
                }

                val artifacts = BdbakRestoreArtifacts(prepared, writePayload)
                val commit = committer.commitArtifacts(artifacts.sources) { refs ->
                    restoredWorkspaceRepository.saveRestoredWorkspaceAtomically(
                        folders = plan.workspace?.folders.orEmpty().map { folder ->
                            RestoredFolderWrite(
                                archiveRef = folder.ref,
                                name = folder.name,
                                isPinned = folder.isPinned
                            )
                        },
                        documents = artifacts.writes(refs),
                        reminders = plan.workspace?.reminders.orEmpty().mapNotNull(::toReminderWrite),
                        learning = plan.workspace?.learning?.toRestoredWrite() ?: RestoredLearningWrite.NONE
                    )
                }
                val workspaceIds = when (commit) {
                    is DocumentCommitResult.Committed -> commit.value
                    is DocumentCommitResult.Failed -> {
                        // The committer took back every ref and copy it made; the sources it was
                        // handed stay this class's to discard.
                        preparer.discardThumbnails(prepared)
                        return@withContext BdbakRestoreCommitResult(restored = 0, failed = documentCount)
                    }
                }
                followUps.afterRestore(workspaceIds)
                signatureHandedOver = true
                BdbakRestoreCommitResult(
                    restored = workspaceIds.documentIds.size,
                    failed = 0,
                    savedSignature = plan.savedSignature
                )
            } catch (cancellation: CancellationException) {
                // A cancelled restore is not a failed one: drop what this pass produced and let the
                // caller's scope die instead of reporting an outcome nobody asked for.
                preparer.discardThumbnails(prepared)
                throw cancellation
            } catch (_: Exception) {
                preparer.discardThumbnails(prepared)
                BdbakRestoreCommitResult(restored = 0, failed = documentCount)
            } finally {
                // The staging directory is wiped by the caller as well; dropping each payload as
                // soon as the commit is over keeps peak disk usage at one library, not two. A
                // committed payload was already deleted by the committer, so this is idempotent.
                stagedRestore.entries.forEach { entry -> runCatchingNonSuspending { entry.plainFile.delete() } }
                stagedRestore.wipeWorkspace()
                if (!signatureHandedOver) plannedSignature?.wipe()
            }
        }

    private fun toReminderWrite(reminder: BdbakWorkspaceReminder): RestoredReminderWrite? {
        val reminderOption = runCatching { DocumentReminderOption.valueOf(reminder.reminderOption) }
            .getOrNull()
            ?: return null
        val source = runCatching { DocumentReminderSource.valueOf(reminder.source) }
            .getOrNull()
            ?: return null
        return RestoredReminderWrite(
            documentRef = reminder.documentRef,
            title = reminder.title,
            dueDate = reminder.dueDate,
            reminderTime = reminder.reminderTime,
            reminderOption = reminderOption,
            source = source,
            createdAt = reminder.createdAt,
            updatedAt = reminder.updatedAt
        )
    }
}

/**
 * [invalidArchive] means the archive itself was refused before any document was prepared: a
 * revision-aware archive whose entries or workspace payload do not add up.
 *
 * [savedSignature] is the archived saved signature, already validated, and only on a committed
 * restore; the receiver writes it after the commit and wipes it.
 */
internal data class BdbakRestoreCommitResult(
    val restored: Int,
    val failed: Int,
    val invalidArchive: Boolean = false,
    val savedSignature: BdbakSavedSignaturePng? = null
) {
    val hasIssues: Boolean = failed > 0 || invalidArchive
}

internal object BdbakRestoreCommitNamePolicy {
    fun uniqueRestoredName(
        entry: BdbakStagedRestoreEntry,
        existingNames: Set<String>,
        requestedTitle: String? = null
    ): String {
        val fallbackBase = entry.manifestEntry.ref
            .replace(Regex("[^A-Za-z0-9._-]+"), " ")
            .trim(' ', '.', '_', '-')
            .ifBlank { "document" }
        val desired = FileNamingUtils.sanitizePdfFileName(
            requestedTitle?.takeIf { it.isNotBlank() } ?: "Restored $fallbackBase.pdf"
        )
        return FileNamingUtils.getUniqueName(desired) { candidate ->
            existingNames.any { it.equals(candidate, ignoreCase = true) }
        }
    }
}
