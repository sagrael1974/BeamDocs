package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource

/**
 * Commits organization metadata and restored document rows as one database transaction.
 * Files must already be prepared before this method is called.
 */
interface RestoredWorkspaceRepository {
    suspend fun saveRestoredWorkspaceAtomically(
        folders: List<RestoredFolderWrite>,
        documents: List<RestoredDocumentWrite>,
        reminders: List<RestoredReminderWrite>
    ): RestoredWorkspaceIds
}

data class RestoredFolderWrite(
    val archiveRef: String,
    val name: String,
    val isPinned: Boolean
)

data class RestoredReminderWrite(
    val documentRef: String,
    val title: String,
    val dueDate: String,
    /** Local `HH:mm`, or null for the default 09:00. */
    val reminderTime: String?,
    val reminderOption: DocumentReminderOption,
    val source: DocumentReminderSource,
    val createdAt: Long,
    val updatedAt: Long
)

data class RestoredWorkspaceIds(
    val documentIdsByArchiveRef: Map<String, Long>,
    val reminders: List<DocumentReminder>
) {
    val documentIds: List<Long>
        get() = documentIdsByArchiveRef.values.toList()
}
