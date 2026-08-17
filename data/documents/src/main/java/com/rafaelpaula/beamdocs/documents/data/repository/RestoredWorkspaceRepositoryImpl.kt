package com.rafaelpaula.beamdocs.documents.data.repository

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RestoredArtifactRegistryWriter
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceIds
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RestoredWorkspaceRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val documentsRepository: DocumentsRepository,
    private val foldersRepository: FoldersRepository,
    private val remindersRepository: DocumentRemindersRepository,
    private val restoredArtifactRegistryWriter: RestoredArtifactRegistryWriter,
    private val dispatchers: CoroutineDispatchers
) : RestoredWorkspaceRepository {

    override suspend fun saveRestoredWorkspaceAtomically(
        folders: List<RestoredFolderWrite>,
        documents: List<RestoredDocumentWrite>,
        reminders: List<RestoredReminderWrite>
    ): RestoredWorkspaceIds = withContext(dispatchers.io) {
        database.withTransaction {
            val folderIdsByRef = resolveFolderIds(folders)
            val writes = documents.map { document ->
                document.copy(
                    folderId = document.folderId ?: document.folderRef?.let(folderIdsByRef::get)
                )
            }
            val documentIds = documentsRepository.saveRestoredDocumentsAtomically(writes)
            check(documentIds.size == writes.size) { "Restored document ids must match their writes." }
            documentIds.zip(writes).forEach { (documentId, write) ->
                restoredArtifactRegistryWriter.mintPendingForRestoredDocument(
                    documentId = documentId,
                    hasThumbnail = !write.thumbnailUri.isNullOrBlank()
                )
            }
            val documentIdsByArchiveRef = documents.mapIndexedNotNull { index, document ->
                document.archiveRef?.let { it to documentIds[index] }
            }.toMap()

            val restoredReminders = reminders.mapNotNull { reminder ->
                val documentId = documentIdsByArchiveRef[reminder.documentRef] ?: return@mapNotNull null
                DocumentReminder(
                    reminderId = UUID.randomUUID().toString(),
                    documentId = documentId,
                    title = reminder.title,
                    dueDate = reminder.dueDate,
                    reminderOption = reminder.reminderOption,
                    source = reminder.source,
                    isPending = false,
                    createdAt = reminder.createdAt,
                    updatedAt = reminder.updatedAt
                )
            }
            restoredReminders.forEach { reminder ->
                remindersRepository.upsertReminder(reminder)
            }

            RestoredWorkspaceIds(
                documentIdsByArchiveRef = documentIdsByArchiveRef,
                reminders = restoredReminders
            )
        }
    }

    private suspend fun resolveFolderIds(
        archivedFolders: List<RestoredFolderWrite>
    ): Map<String, Long?> {
        val existingByName = foldersRepository.getFolders().first()
            .mapNotNull { folder ->
                folder.name.normalizeRestoreFolderName()?.let { it.restoreFolderKey() to folder }
            }
            .toMap()
            .toMutableMap()
        val idsByRef = mutableMapOf<String, Long?>()

        archivedFolders.forEach { archivedFolder ->
            val normalizedName = archivedFolder.name.normalizeRestoreFolderName()
            if (normalizedName == null) {
                idsByRef[archivedFolder.archiveRef] = null
                return@forEach
            }

            val key = normalizedName.restoreFolderKey()
            val folderId = existingByName[key]?.id ?: runCatching {
                foldersRepository.createFolder(normalizedName).also { createdId ->
                    foldersRepository.setFolderPinned(createdId, archivedFolder.isPinned)
                }
            }.getOrElse { error ->
                if (error is FolderException) null else throw error
            }
            idsByRef[archivedFolder.archiveRef] = folderId
            if (folderId != null && existingByName[key] == null) {
                foldersRepository.getFolderById(folderId)?.let { existingByName[key] = it }
            }
        }
        return idsByRef
    }

    private fun String.normalizeRestoreFolderName(): String? =
        trim()
            .replace(Regex("\\s+"), " ")
            .takeIf { it.isNotEmpty() }

    private fun String.restoreFolderKey(): String = lowercase(Locale.ROOT)
}
