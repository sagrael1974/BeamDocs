package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStagedRestoreEntry
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceDocument
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceReminder
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.core.file.FileNamingUtils
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

class CommitBdbakRestoreUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val restoredWorkspaceRepository: RestoredWorkspaceRepository,
    private val documentStore: SecureDocumentStore,
    private val ocrScheduler: OcrScheduler,
    private val reminderScheduler: ReminderScheduler,
    private val enqueueAutoBackupCatchUp: EnqueueAutoBackupCatchUpUseCase,
    private val settingsRepository: SettingsRepository,
    private val privacyLogger: PrivacyLogger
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
                        prepared.cleanupArtifacts()
                        return@withContext BdbakRestoreCommitResult(restored = 0, failed = documentEntries.size)
                    }
                    prepared += result
                    existingNames += fileName
                }

                val workspaceIds = restoredWorkspaceRepository.saveRestoredWorkspaceAtomically(
                    folders = workspacePayload?.folders.orEmpty().map { folder ->
                        RestoredFolderWrite(
                            archiveRef = folder.ref,
                            name = folder.name,
                            isPinned = folder.isPinned
                        )
                    },
                    documents = prepared.map { it.toWrite() },
                    reminders = workspacePayload?.reminders.orEmpty().mapNotNull(::toReminderWrite)
                )
                enqueueOcrBestEffort(workspaceIds.documentIds)
                scheduleRestoredReminders(workspaceIds.reminders)
                enqueueAutoBackupCatchUpIfReady(workspaceIds.documentIds)
                BdbakRestoreCommitResult(restored = workspaceIds.documentIds.size, failed = 0)
            } catch (_: Exception) {
                prepared.cleanupArtifacts()
                BdbakRestoreCommitResult(restored = 0, failed = documentEntries.size)
            } finally {
                // The staging directory is wiped by the caller as well; dropping each payload as
                // soon as it is committed keeps peak disk usage at one library, not two.
                stagedRestore.entries.forEach { entry -> runCatching { entry.plainFile.delete() } }
            }
        }

    private fun prepareEntry(
        entry: BdbakStagedRestoreEntry,
        fileName: String,
        createdAt: Long,
        workspaceDocument: BdbakWorkspaceDocument?
    ): PreparedRestoreEntry? {
        val plainFile = runCatching { documentStore.createDocumentFile(fileName) }
            .getOrNull()
            ?: return null
        var plainPath: String? = plainFile.absolutePath
        var securePath: String? = null
        var thumbnailPath: String? = null

        return try {
            entry.plainFile.copyTo(plainFile, overwrite = true)
            val validation = documentStore.validatePdf(plainFile.absolutePath)
            if (validation !is PdfValidationResult.Valid) return null

            thumbnailPath = documentStore.generateThumbnail(plainFile.absolutePath)
            securePath = documentStore.securePdf(plainFile.absolutePath)
                ?: return null
            plainPath = null

            PreparedRestoreEntry(
                fileName = fileName,
                fileUri = securePath,
                thumbnailUri = thumbnailPath,
                pageCount = validation.pageCount,
                fileSizeBytes = validation.sizeBytes,
                createdAt = createdAt,
                archiveRef = entry.manifestEntry.ref,
                folderRef = workspaceDocument?.folderRef,
                isFavorite = workspaceDocument?.isFavorite ?: false
            )
        } catch (_: Exception) {
            null
        } finally {
            if (securePath == null) {
                plainPath?.let(documentStore::deleteArtifact)
                thumbnailPath?.let(documentStore::deleteArtifact)
            }
        }
    }

    private fun enqueueOcrBestEffort(documentIds: List<Long>) {
        var failed = 0
        documentIds.forEach { id ->
            runCatching { ocrScheduler.enqueue(id) }
                .onFailure { failed++ }
        }
        if (failed > 0) {
            privacyLogger.warn(
                code = SafeErrorCode.of("restore_ocr_enqueue_failed"),
                metadata = PrivacyMetadata.of(
                    "failedCount" to PrivacySafeString.safe(failed.toString())
                )
            )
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
            reminderOption = reminderOption,
            source = source,
            createdAt = reminder.createdAt,
            updatedAt = reminder.updatedAt
        )
    }

    private fun scheduleRestoredReminders(
        reminders: List<DocumentReminder>
    ) {
        val today = LocalDate.now()
        reminders.forEach { reminder ->
            val dueDate = runCatching { LocalDate.parse(reminder.dueDate) }.getOrNull()
            if (dueDate != null && !dueDate.isBefore(today)) {
                runCatching { reminderScheduler.schedule(reminder) }
            }
        }
    }

    private suspend fun enqueueAutoBackupCatchUpIfReady(documentIds: List<Long>) {
        try {
            val settings = settingsRepository.backupSettingsFlow.first()
            if (settings.autoBackupEnabled &&
                settings.treeUri != null &&
                settings.folderAccessState == BackupFolderAccessState.AVAILABLE
            ) {
                enqueueAutoBackupCatchUp.forDocuments(documentIds)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Auto-backup catch-up is best effort after the restore transaction commits.
        }
    }

    private fun List<PreparedRestoreEntry>.cleanupArtifacts() {
        forEach { entry ->
            entry.thumbnailUri?.let(documentStore::deleteArtifact)
            documentStore.deleteArtifact(entry.fileUri)
        }
    }

    private data class PreparedRestoreEntry(
        val fileName: String,
        val fileUri: String,
        val thumbnailUri: String?,
        val pageCount: Int,
        val fileSizeBytes: Long?,
        val createdAt: Long,
        val archiveRef: String,
        val folderRef: String?,
        val isFavorite: Boolean
    ) {
        fun toWrite(): RestoredDocumentWrite =
            RestoredDocumentWrite(
                archiveRef = archiveRef,
                fileName = fileName,
                fileUri = fileUri,
                thumbnailUri = thumbnailUri,
                pageCount = pageCount,
                fileSizeBytes = fileSizeBytes,
                sourceType = SOURCE_TYPE_RESTORE,
                folderRef = folderRef,
                isFavorite = isFavorite,
                isPending = false,
                createdAt = createdAt
            )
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
