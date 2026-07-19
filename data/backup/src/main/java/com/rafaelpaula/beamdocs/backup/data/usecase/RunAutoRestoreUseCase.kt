package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.DataAutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreErrorType
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

class RunAutoRestoreUseCase @Inject constructor(
    private val reader: ExternalPdfBackupReader,
    private val documentsRepository: DocumentsRepository,
    private val foldersRepository: FoldersRepository,
    private val documentStore: SecureDocumentStore,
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
                val savedPath = runCatching {
                    documentStore.savePdf(pdfUri, document.backupFileName)
                }.getOrNull()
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
                val securePath = documentStore.securePdf(savedPath)
                if (securePath == null) {
                    documentStore.deleteArtifact(savedPath)
                    thumbnail?.let(documentStore::deleteArtifact)
                    failed += 1
                    return@forEach
                }
                val documentId = runCatching {
                    documentsRepository.saveDocument(
                        fileName = document.backupFileName,
                        fileUri = securePath,
                        thumbnailUri = thumbnail,
                        pageCount = validation.pageCount,
                        fileSizeBytes = validation.sizeBytes,
                        requiresSignature = false,
                        sourceType = SOURCE_TYPE_RESTORE,
                        isPending = false
                    )
                }.getOrElse {
                    documentStore.deleteArtifact(securePath)
                    thumbnail?.let(documentStore::deleteArtifact)
                    failed += 1
                    return@forEach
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
