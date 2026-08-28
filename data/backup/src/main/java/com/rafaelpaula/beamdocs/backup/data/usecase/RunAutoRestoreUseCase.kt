package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.DataAutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreErrorType
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.file.PdfFileSizeLimitExceededException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Restores the PDFs of an external backup folder, one document at a time.
 *
 * Each entry is committed ref-first through [DocumentArtifactCommitter]: the validated plaintext
 * copy and its thumbnail are adopted under fresh refs, and the row that owns them is written inside
 * the committing transaction. A restored artifact therefore never enters the pool of legacy
 * locators the migration still has to convert, and a kill between the bytes and the row leaves a
 * journal entry the recovery pass can take back instead of an orphan file.
 *
 * **ADR-2, restore branch:** restore always mints new refs and never resurrects a `DELETED` one. It
 * has no ref to re-verify — the archive carries files, not registry rows — so there is nothing to
 * match against and matching would be wrong: a ref that was deliberately deleted names an artifact
 * the user removed, not this one. `MISSING -> AVAILABLE` re-verification stays the rule for every
 * other path that makes an artifact come back.
 *
 * The counters are unchanged by the commit path: an unreadable or invalid PDF is `skipped`, a
 * failure to produce or commit it is `failed`, and every failing branch deletes exactly the sources
 * this class produced.
 */
class RunAutoRestoreUseCase @Inject constructor(
    private val reader: ExternalPdfBackupReader,
    private val documentsRepository: DocumentsRepository,
    private val foldersRepository: FoldersRepository,
    private val documentStore: SecureDocumentStore,
    private val committer: DocumentArtifactCommitter,
    private val ocrScheduler: OcrScheduler
) {
    suspend operator fun invoke(selectedRef: AutoRestoreSelectedRef): AutoRestoreResult =
        withContext(Dispatchers.IO) {
            val dataRef = selectedRef as? DataAutoRestoreSelectedRef
                ?: return@withContext AutoRestoreResult(
                    restored = 0,
                    skipped = selectedRef.entryCount,
                    failed = 0,
                    errorType = AutoRestoreErrorType.MANIFEST_CHANGED
                )
            if (!reader.isSameManifest(dataRef)) {
                return@withContext AutoRestoreResult(
                    restored = 0,
                    skipped = dataRef.entries.size,
                    failed = 0,
                    errorType = AutoRestoreErrorType.MANIFEST_CHANGED
                )
            }

            val folders = foldersRepository.getFolders().first()
            val folderCache = mutableMapOf<String, Long?>()
            var restored = 0
            var skipped = 0
            var failed = 0

            dataRef.entries.forEach { entry ->
                val document = entry.manifestDocument
                val pdfUri = OperationalUri.from(entry.pdfUri)
                val savedPath = try {
                    documentStore.savePdf(pdfUri, document.backupFileName)
                } catch (_: PdfFileSizeLimitExceededException) {
                    skipped += 1
                    return@forEach
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    null
                }
                if (savedPath == null) {
                    failed += 1
                    return@forEach
                }

                val validation = documentStore.validatePdf(savedPath)
                if (validation !is PdfValidationResult.Valid) {
                    documentStore.deleteArtifact(savedPath)
                    skipped += 1
                    return@forEach
                }

                val thumbnail = documentStore.generateThumbnail(savedPath)
                val commit = try {
                    committer.commit(
                        pdfSourcePath = savedPath,
                        thumbnailSourcePath = thumbnail
                    ) { pdfRef, thumbnailRef ->
                        documentsRepository.saveDocument(
                            fileName = document.backupFileName,
                            fileUri = pdfRef,
                            thumbnailUri = thumbnailRef,
                            pageCount = validation.pageCount,
                            fileSizeBytes = validation.sizeBytes,
                            requiresSignature = false,
                            sourceType = SOURCE_TYPE_RESTORE,
                            isPending = false
                        )
                    }
                } catch (cancellation: CancellationException) {
                    // A cancelled restore is not a failed entry: drop what this pass produced and
                    // let the caller's scope die instead of reporting an outcome nobody asked for.
                    discardSources(savedPath, thumbnail)
                    throw cancellation
                } catch (_: Exception) {
                    discardSources(savedPath, thumbnail)
                    failed += 1
                    return@forEach
                }
                val documentId = when (commit) {
                    is DocumentCommitResult.Committed -> commit.value
                    is DocumentCommitResult.Failed -> {
                        // The committer took back the refs and the copies it made; the sources it
                        // was handed stay this class's to delete.
                        discardSources(savedPath, thumbnail)
                        failed += 1
                        return@forEach
                    }
                }

                val folderId = document.folderName
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?.let { folderName ->
                        folderCache.getOrPut(folderName) {
                            resolveRestoreFolderId(
                                existingFolders = folders,
                                folderName = folderName,
                                restoreSource = dataRef.sourceLabel
                            )
                        }
                    }
                if (folderId != null) {
                    documentsRepository.moveDocumentsToFolder(listOf(documentId), folderId)
                }
                ocrScheduler.enqueue(documentId)
                restored += 1
            }

            AutoRestoreResult(restored = restored, skipped = skipped, failed = failed)
        }

    /**
     * The plaintext sources this class produced. A committed entry has already had them deleted by
     * the committer, so this runs on the failing branches alone.
     */
    private fun discardSources(pdfPath: String, thumbnailPath: String?) {
        documentStore.deleteArtifact(pdfPath)
        thumbnailPath?.let(documentStore::deleteArtifact)
    }

    private suspend fun resolveRestoreFolderId(
        existingFolders: List<FolderItem>,
        folderName: String,
        restoreSource: String
    ): Long? {
        val exactMatches = existingFolders.filter { it.name == folderName }
        return when (exactMatches.size) {
            0 -> createFolderOrNull(folderName)
            1 -> exactMatches.single().id
            else -> createAmbiguousRestoreFolder(folderName, restoreSource)
        }
    }

    private suspend fun createAmbiguousRestoreFolder(folderName: String, restoreSource: String): Long? {
        val baseName = "$folderName (Restored $restoreSource)"
        createFolderOrNull(baseName)?.let { return it }
        for (index in 2..99) {
            createFolderOrNull("$folderName (Restored $restoreSource $index)")?.let { return it }
        }
        return null
    }

    private suspend fun createFolderOrNull(name: String): Long? =
        try {
            foldersRepository.createFolder(name)
        } catch (_: FolderException) {
            null
        }
}
