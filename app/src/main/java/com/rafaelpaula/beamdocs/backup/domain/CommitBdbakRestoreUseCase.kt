package com.rafaelpaula.beamdocs.backup.domain

import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStagedRestoreEntry
import com.rafaelpaula.beamdocs.core.file.FileNamingUtils
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class CommitBdbakRestoreUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val documentStore: SecureDocumentStore,
    private val ocrScheduler: OcrScheduler
) {
    suspend operator fun invoke(stagedRestore: BdbakRestoreStageResult.Success): BdbakRestoreCommitResult =
        withContext(Dispatchers.IO) {
            val existingNames = documentsRepository.getDocuments()
                .first()
                .map { it.fileName }
                .toMutableSet()
            var restored = 0
            var failed = 0

            stagedRestore.entries.forEach { entry ->
                val fileName = BdbakRestoreCommitNamePolicy.uniqueRestoredName(
                    entry = entry,
                    existingNames = existingNames
                )
                val result = commitEntry(entry, fileName)
                when (result) {
                    is CommitEntryResult.Success -> {
                        existingNames += fileName
                        ocrScheduler.enqueue(result.documentId)
                        restored += 1
                    }
                    CommitEntryResult.Failed -> failed += 1
                }
            }

            BdbakRestoreCommitResult(restored = restored, failed = failed)
        }

    private suspend fun commitEntry(
        entry: BdbakStagedRestoreEntry,
        fileName: String
    ): CommitEntryResult {
        val plainFile = runCatching { documentStore.createDocumentFile(fileName) }
            .getOrNull()
            ?: return CommitEntryResult.Failed
        var plainPath: String? = plainFile.absolutePath
        var securePath: String? = null
        var thumbnailPath: String? = null
        var committed = false

        return try {
            plainFile.writeBytes(entry.plainBytes)
            val validation = documentStore.validatePdf(plainFile.absolutePath)
            if (validation !is PdfValidationResult.Valid) return CommitEntryResult.Failed

            thumbnailPath = documentStore.generateThumbnail(plainFile.absolutePath)
            securePath = documentStore.securePdf(plainFile.absolutePath)
                ?: return CommitEntryResult.Failed
            plainPath = null

            val documentId = documentsRepository.saveDocument(
                fileName = fileName,
                fileUri = securePath,
                thumbnailUri = thumbnailPath,
                pageCount = validation.pageCount,
                requiresSignature = false,
                sourceType = SOURCE_TYPE_RESTORE,
                isPending = false
            )
            committed = true
            CommitEntryResult.Success(documentId)
        } catch (_: Exception) {
            CommitEntryResult.Failed
        } finally {
            entry.plainBytes.fill(0)
            if (!committed) {
                plainPath?.let(documentStore::deleteArtifact)
                thumbnailPath?.let(documentStore::deleteArtifact)
                securePath?.let(documentStore::deleteArtifact)
            }
        }
    }

    private sealed interface CommitEntryResult {
        data class Success(val documentId: Long) : CommitEntryResult
        data object Failed : CommitEntryResult
    }
}

internal data class BdbakRestoreCommitResult(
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
