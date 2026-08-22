package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStagedRestoreEntry
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceDocument
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceReminder
import com.rafaelpaula.beamdocs.backup.data.RestoreFollowUpScheduler
import com.rafaelpaula.beamdocs.core.file.FileNamingUtils
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.BatchArtifactSources
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Commits a staged `.bdbak` archive as one workspace.
 *
 * **One intent for the whole restore (S0-c4b).** Every document's PDF and thumbnail are reserved,
 * copied and closed under a single [DocumentArtifactCommitter.commitBatch] intent, and the folders,
 * documents and reminders are written inside that intent's committing transaction. So the archive
 * lands whole or not at all, including after a process death: either the transaction wrote
 * everything and closed the intent, or recovery takes back the complete set of reserved refs. N
 * independent intents would add recovery states this restore's semantics cannot produce.
 *
 * **The staged payload is the source.** The archive entry is already a plaintext PDF on disk, and a
 * committed row owns a ref rather than a path, so the file name is metadata and there is nothing to
 * materialise first. The committer copies straight from the staging file under a fresh storage key.
 * Peak disk therefore stays what it was when `securePdf` encrypted in place: the staged library plus
 * one key-addressed copy, never a third plaintext copy per document.
 *
 * **Who owns which file.** On success the committer deletes the sources it adopted — the staged PDFs
 * and the generated thumbnails. On a declined row, a failure or a cancellation it deletes nothing,
 * and this class cleans up instead: the thumbnails it generated explicitly, the staged payloads
 * through the `finally` that runs on every path. Both deletions are idempotent, so a source is never
 * left behind and never deleted twice.
 *
 * **ADR-2, restore branch:** restore mints fresh refs and never resurrects a `DELETED` one. An
 * archive carries files, not registry rows, so there is no ref to re-verify.
 */
class CommitBdbakRestoreUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val restoredWorkspaceRepository: RestoredWorkspaceRepository,
    private val documentStore: SecureDocumentStore,
    private val committer: DocumentArtifactCommitter,
    private val followUps: RestoreFollowUpScheduler
) {
    internal suspend operator fun invoke(stagedRestore: BdbakRestoreStageResult.Success): BdbakRestoreCommitResult =
        withContext(Dispatchers.IO) {
            val existingNames = documentsRepository.getDocuments()
                .first()
                .map { it.fileName }
                .toMutableSet()
            val prepared = mutableListOf<PreparedRestoreEntry>()
            val workspacePayload = stagedRestore.workspaceEntry
                ?.let { entry ->
                    runCatching { BdbakWorkspacePayloadCodec.decode(entry.plainFile.readBytes()) }
                        .getOrNull()
                }
            val workspaceDocuments = workspacePayload?.documents?.associateBy { it.ref }.orEmpty()
            // The workspace payload is not a document; it is read separately and never committed.
            val documentEntries = stagedRestore.documentEntries

            try {
                documentEntries.forEach { entry ->
                    val workspaceDocument = workspaceDocuments[entry.manifestEntry.ref]
                    val fileName = BdbakRestoreCommitNamePolicy.uniqueRestoredName(
                        entry = entry,
                        existingNames = existingNames,
                        requestedTitle = workspaceDocument?.title
                    )
                    val result = prepareEntry(
                        entry = entry,
                        fileName = fileName,
                        createdAt = workspaceDocument?.createdAt ?: entry.manifestEntry.createdAt,
                        workspaceDocument = workspaceDocument
                    )
                    if (result == null) {
                        prepared.discardGeneratedThumbnails()
                        return@withContext BdbakRestoreCommitResult(restored = 0, failed = documentEntries.size)
                    }
                    prepared += result
                    existingNames += fileName
                }

                val commit = committer.commitBatch(prepared.map { it.toSources() }) { refs ->
                    restoredWorkspaceRepository.saveRestoredWorkspaceAtomically(
                        folders = workspacePayload?.folders.orEmpty().map { folder ->
                            RestoredFolderWrite(
                                archiveRef = folder.ref,
                                name = folder.name,
                                isPinned = folder.isPinned
                            )
                        },
                        documents = prepared.mapIndexed { index, entry -> entry.toWrite(refs[index]) },
                        reminders = workspacePayload?.reminders.orEmpty().mapNotNull(::toReminderWrite)
                    )
                }
                val workspaceIds = when (commit) {
                    is DocumentCommitResult.Committed -> commit.value
                    is DocumentCommitResult.Failed -> {
                        // The committer took back every ref and copy it made; the sources it was
                        // handed stay this class's to discard.
                        prepared.discardGeneratedThumbnails()
                        return@withContext BdbakRestoreCommitResult(restored = 0, failed = documentEntries.size)
                    }
                }
                followUps.afterRestore(workspaceIds)
                BdbakRestoreCommitResult(restored = workspaceIds.documentIds.size, failed = 0)
            } catch (cancellation: CancellationException) {
                // A cancelled restore is not a failed one: drop what this pass produced and let the
                // caller's scope die instead of reporting an outcome nobody asked for.
                prepared.discardGeneratedThumbnails()
                throw cancellation
            } catch (_: Exception) {
                prepared.discardGeneratedThumbnails()
                BdbakRestoreCommitResult(restored = 0, failed = documentEntries.size)
            } finally {
                // The staging directory is wiped by the caller as well; dropping each payload as
                // soon as the commit is over keeps peak disk usage at one library, not two. A
                // committed payload was already deleted by the committer, so this is idempotent.
                stagedRestore.entries.forEach { entry -> runCatching { entry.plainFile.delete() } }
            }
        }

    /**
     * Validates the staged payload and produces its thumbnail. Nothing is copied here: the staged
     * file itself is handed to the committer, so a failure at this step leaves only the thumbnail
     * this call may have generated.
     */
    private fun prepareEntry(
        entry: BdbakStagedRestoreEntry,
        fileName: String,
        createdAt: Long,
        workspaceDocument: BdbakWorkspaceDocument?
    ): PreparedRestoreEntry? {
        val sourcePath = entry.plainFile.absolutePath
        var thumbnailPath: String? = null
        var prepared = false

        return try {
            val validation = documentStore.validatePdf(sourcePath)
            if (validation !is PdfValidationResult.Valid) return null

            thumbnailPath = documentStore.generateThumbnail(sourcePath)
            prepared = true

            PreparedRestoreEntry(
                fileName = fileName,
                sourcePath = sourcePath,
                thumbnailSourcePath = thumbnailPath,
                pageCount = validation.pageCount,
                fileSizeBytes = validation.sizeBytes,
                createdAt = createdAt,
                archiveRef = entry.manifestEntry.ref,
                folderRef = workspaceDocument?.folderRef,
                isFavorite = workspaceDocument?.isFavorite ?: false
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        } finally {
            if (!prepared) thumbnailPath?.let(documentStore::deleteArtifact)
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

    /**
     * The thumbnails this class generated. The staged PDFs are not touched here: they are the
     * archive's own payload and the `finally` above removes them on every path.
     */
    private fun List<PreparedRestoreEntry>.discardGeneratedThumbnails() {
        forEach { entry -> entry.thumbnailSourcePath?.let(documentStore::deleteArtifact) }
    }

    private data class PreparedRestoreEntry(
        val fileName: String,
        val sourcePath: String,
        val thumbnailSourcePath: String?,
        val pageCount: Int,
        val fileSizeBytes: Long?,
        val createdAt: Long,
        val archiveRef: String,
        val folderRef: String?,
        val isFavorite: Boolean
    ) {
        fun toSources(): BatchArtifactSources = BatchArtifactSources(
            pdfSourcePath = sourcePath,
            thumbnailSourcePath = thumbnailSourcePath
        )

        fun toWrite(refs: CommittedArtifactRefs): RestoredDocumentWrite =
            RestoredDocumentWrite(
                archiveRef = archiveRef,
                fileName = fileName,
                fileRef = refs.pdfRef,
                thumbnailRef = refs.thumbnailRef,
                pageCount = pageCount,
                fileSizeBytes = fileSizeBytes,
                sourceType = SOURCE_TYPE_RESTORE,
                folderRef = folderRef,
                isFavorite = isFavorite,
                isPending = false,
                createdAt = createdAt
            )

        override fun toString(): String = "PreparedRestoreEntry(redacted)"
    }
}

data class BdbakRestoreCommitResult(
    val restored: Int,
    val failed: Int
) {
    val hasIssues: Boolean = failed > 0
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
