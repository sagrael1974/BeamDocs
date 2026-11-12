package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderSchedulePolicy

/**
 * Turns a library snapshot into the archive's workspace payload.
 *
 * Folder refs are positional and mean nothing outside the archive: the target device has its own
 * folder ids, and leaking the source ids would buy nothing. Only documents that survived the
 * streaming pre-pass are described — a payload entry for a document that never made it into the
 * archive would point at nothing on restore.
 */
internal object BdbakWorkspacePayloadBuilder {

    /** Archive-local ref per folder id, assigned in snapshot order. */
    fun folderRefsById(folders: List<FolderItem>): Map<Long, String> =
        folders.withIndex().associate { (index, folder) -> folder.id to "folder_$index" }

    fun build(
        snapshot: BackupWorkspaceSnapshot,
        folderRefById: Map<Long, String>,
        documentRefById: Map<Long, String>,
        revisionByDocumentId: Map<Long, BdbakWorkspaceRevision> = emptyMap(),
        savedSignature: BdbakSavedSignaturePng? = null
    ): BdbakWorkspacePayload {
        val includedDocuments = snapshot.documents.filter { it.id in documentRefById }
        return BdbakWorkspacePayload(
            folders = snapshot.folders.mapNotNull { folder ->
                folderRefById[folder.id]?.let { ref ->
                    BdbakWorkspaceFolder(
                        ref = ref,
                        name = folder.name,
                        isPinned = folder.isPinned,
                        createdAt = folder.createdAt
                    )
                }
            },
            documents = includedDocuments.map { document ->
                BdbakWorkspaceDocument(
                    ref = documentRefById.getValue(document.id),
                    title = document.fileName,
                    createdAt = document.createdAt,
                    pageCount = document.pageCount,
                    fileSizeBytes = document.fileSizeBytes,
                    folderRef = document.folderId?.let(folderRefById::get),
                    isFavorite = document.isFavorite,
                    revision = revisionByDocumentId[document.id],
                    origin = BdbakDocumentOrigin.of(document)
                )
            },
            reminders = snapshot.reminders.mapNotNull { reminder ->
                documentRefById[reminder.documentId]?.let { documentRef ->
                    BdbakWorkspaceReminder(
                        documentRef = documentRef,
                        title = reminder.title,
                        dueDate = reminder.dueDate,
                        reminderTime = ReminderSchedulePolicy.timeForArchive(reminder.reminderTime),
                        reminderOption = reminder.reminderOption.name,
                        source = reminder.source.name,
                        createdAt = reminder.createdAt,
                        updatedAt = reminder.updatedAt
                    )
                }
            },
            learning = BdbakWorkspaceLearning.of(snapshot.learning, folderRefById),
            savedSignature = savedSignature
        )
    }
}
