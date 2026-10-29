package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * The work auto-restore does for a document *after* its commit: put it back into the folder the
 * backup names, and queue its text recognition.
 *
 * The document already exists and is readable at this point, so neither step may turn it into a
 * failed entry or stop the batch. The two steps are independent: a folder that cannot be restored
 * still gets its OCR request, and an OCR request that cannot be queued does not undo the folder.
 * Cancellation is not a business outcome and always propagates.
 *
 * Folder lookups belong to one restore run ([startRun]); nothing is cached between runs, because a
 * folder the user renamed or deleted since the last run must be resolved again.
 */
class AutoRestoreFollowUp @Inject constructor(
    private val foldersRepository: FoldersRepository,
    private val documentsRepository: DocumentsRepository,
    private val enqueueDocumentOcr: EnqueueDocumentOcrUseCase
) {
    fun startRun(restoreSource: String): Run = Run(restoreSource)

    inner class Run internal constructor(private val restoreSource: String) {
        private var existingFolders: List<FolderItem>? = null
        private val folderIds = mutableMapOf<String, Long?>()

        suspend fun afterCommit(documentId: Long, folderName: String?): AutoRestoreFollowUpOutcome =
            AutoRestoreFollowUpOutcome(
                filed = fileIntoFolder(documentId, folderName),
                ocrQueued = enqueueOcr(documentId)
            )

        /** A document whose backup names no folder is filed by definition. */
        private suspend fun fileIntoFolder(documentId: Long, folderName: String?): Boolean {
            val name = folderName?.trim()?.takeIf(String::isNotBlank) ?: return true
            return try {
                val folderId = folderIds.getOrPut(name) { resolveFolderId(name) } ?: return false
                documentsRepository.moveDocumentsToFolder(listOf(documentId), folderId)
                true
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                false
            }
        }

        private fun enqueueOcr(documentId: Long): Boolean =
            try {
                enqueueDocumentOcr.withoutStatus(documentId)
                true
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                false
            }

        private suspend fun resolveFolderId(folderName: String): Long? {
            val folders = existingFolders ?: foldersRepository.getFolders().first().also {
                existingFolders = it
            }
            val exactMatches = folders.filter { it.name == folderName }
            return when (exactMatches.size) {
                0 -> createFolderOrNull(folderName)
                1 -> exactMatches.single().id
                else -> createAmbiguousRestoreFolder(folderName)
            }
        }

        private suspend fun createAmbiguousRestoreFolder(folderName: String): Long? {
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
}

data class AutoRestoreFollowUpOutcome(val filed: Boolean, val ocrQueued: Boolean) {
    val complete: Boolean get() = filed && ocrQueued
}
