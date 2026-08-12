package com.rafaelpaula.beamdocs.backup.domain

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem

/**
 * One consistent view of everything a `.bdbak` archive describes.
 *
 * Documents, folders and reminders live in three repositories the user can change while a backup
 * runs. Reading them separately would produce an archive whose manifest disagrees with its own
 * payload, so they are read together — see [BackupSnapshotRepository].
 */
data class BackupWorkspaceSnapshot(
    val documents: List<DocumentItem>,
    val folders: List<FolderItem>,
    val reminders: List<DocumentReminder>
)

/**
 * Single read of the library for backup purposes.
 *
 * The implementation lives where the database does and must take all three lists inside one
 * transaction; three independent `Flow.first()` calls are three separate reads at three separate
 * moments. A document created after the snapshot simply belongs to the next backup.
 */
interface BackupSnapshotRepository {
    suspend fun snapshot(): BackupWorkspaceSnapshot
}
