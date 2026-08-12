package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStagedRestoreEntry
import com.rafaelpaula.beamdocs.core.file.FileNamingUtils
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

class CommitBdbakRestoreUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val documentStore: SecureDocumentStore,
    private val ocrScheduler: OcrScheduler,
    private val privacyLogger: PrivacyLogger
) {
    internal suspend operator fun invoke(stagedRestore: BdbakRestoreStageResult.Success): BdbakRestoreCommitResult =
        withContext(Dispatchers.IO) {
            val existingNames = documentsRepository.getDocuments()
                .first()
                .map { it.fileName }
                .toMutableSet()
            val prepared = mutableListOf<PreparedRestoreEntry>()
            // The workspace payload is not a document; it is read separately and never committed.
            val documentEntries = stagedRestore.documentEntries

            try {
                documentEntries.forEach { entry ->
                    val fileName = BdbakRestoreCommitNamePolicy.uniqueRestoredName(
                        entry = entry,
                        existingNames = existingNames
                    )
                    val result = prepareEntry(entry, fileName)
                    if (result == null) {
                        prepared.cleanupArtifacts()
                        return@withContext BdbakRestoreCommitResult(restored = 0, failed = documentEntries.size)
                    }
                    prepared += result
                    existingNames += fileName
                }

                val ids = documentsRepository.saveRestoredDocumentsAtomically(
                    prepared.map { it.toWrite() }
                )
                enqueueOcrBestEffort(ids)
                BdbakRestoreCommitResult(restored = ids.size, failed = 0)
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
        fileName: String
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
                createdAt = entry.manifestEntry.createdAt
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
        val createdAt: Long
    ) {
        fun toWrite(): RestoredDocumentWrite =
            RestoredDocumentWrite(
                fileName = fileName,
                fileUri = fileUri,
                thumbnailUri = thumbnailUri,
                pageCount = pageCount,
                fileSizeBytes = fileSizeBytes,
                sourceType = SOURCE_TYPE_RESTORE,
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
        existingNames: Set<String>
    ): String {
        val safeBase = entry.manifestEntry.ref
            .replace(Regex("[^A-Za-z0-9._-]+"), " ")
            .trim(' ', '.', '_', '-')
            .ifBlank { "document" }
        val desired = FileNamingUtils.sanitizePdfFileName("Restored $safeBase.pdf")
        return FileNamingUtils.getUniqueName(desired) { candidate ->
            existingNames.any { it.equals(candidate, ignoreCase = true) }
        }
    }
}
