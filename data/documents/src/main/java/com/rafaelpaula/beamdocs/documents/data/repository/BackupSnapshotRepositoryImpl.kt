package com.rafaelpaula.beamdocs.documents.data.repository

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads documents, folders and committed reminders in a single transaction.
 *
 * Pending scan drafts (`isPending = 1`) and pending reminders are excluded, matching what the rest
 * of the app treats as the committed library. That is intended: an unreviewed draft is not part of
 * the user's library yet and must not end up in a backup.
 */
@Singleton
class BackupSnapshotRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val documentsDao: DocumentsDao,
    private val folderDao: FolderDao,
    private val reminderDao: DocumentReminderDao
) : BackupSnapshotRepository {

    override suspend fun snapshot(): BackupWorkspaceSnapshot = database.withTransaction {
        BackupWorkspaceSnapshot(
            documents = documentsDao.getAllSnapshot().map { it.toDomain() },
            folders = folderDao.getAllFoldersSnapshot().map { it.toDomain() },
            reminders = reminderDao.getCommittedSnapshot().map { it.toDomain() }
        )
    }
}
