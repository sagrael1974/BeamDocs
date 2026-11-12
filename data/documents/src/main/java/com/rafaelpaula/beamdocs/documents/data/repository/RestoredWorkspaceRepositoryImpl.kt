package com.rafaelpaula.beamdocs.documents.data.repository

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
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
    private val learningWriter: RestoredLearningWriter,
    private val dispatchers: CoroutineDispatchers
) : RestoredWorkspaceRepository {

    /**
     * The document rows arrive owning committed refs (S0-c4b), so this transaction mints nothing of
     * its own. It used to add a `MIGRATION_PENDING` registry row per restored locator, because the
     * columns held paths the later materialiser still had to convert; a restored artifact no longer
     * enters that pool at all.
     *
     * Learning (BK2b) resolves its folder refs through the same map as the documents, so a rule or
     * preference lands on exactly the folder its documents land in.
     */
    override suspend fun saveRestoredWorkspaceAtomically(
        folders: List<RestoredFolderWrite>,
        documents: List<RestoredDocumentWrite>,
        reminders: List<RestoredReminderWrite>,
        learning: RestoredLearningWrite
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
            val documentIdsByArchiveRef = documents.mapIndexedNotNull { index, document ->
                document.archiveRef?.let { it to documentIds[index] }
            }.toMap()

            val restoredReminders = reminders.deduplicateByDocument().mapNotNull { reminder ->
                val documentId = documentIdsByArchiveRef[reminder.documentRef] ?: return@mapNotNull null
                DocumentReminder(
                    reminderId = UUID.randomUUID().toString(),
                    documentId = documentId,
                    title = reminder.title,
                    dueDate = reminder.dueDate,
                    reminderTime = reminder.reminderTime,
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
            learningWriter.write(learning, folderIdsByRef)

            RestoredWorkspaceIds(
                documentIdsByArchiveRef = documentIdsByArchiveRef,
                reminders = restoredReminders
            )
        }
    }

    /**
     * An archive may carry several reminders for one document; the workspace holds exactly one.
     * The survivor is picked with the same order the 27 to 28 migration uses - earliest `dueDate`,
     * then earliest `createdAt` - so a restore and an upgrade collapse duplicates identically.
     * Archive order settles a full tie, because restored reminders have no id yet.
     */
    private fun List<RestoredReminderWrite>.deduplicateByDocument(): List<RestoredReminderWrite> =
        groupBy { it.documentRef }
            .values
            .mapNotNull { group ->
                group.minWithOrNull(compareBy({ it.dueDate }, { it.createdAt }))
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
            val folderId = existingByName[key]?.id ?: suspendRunCatching {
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
