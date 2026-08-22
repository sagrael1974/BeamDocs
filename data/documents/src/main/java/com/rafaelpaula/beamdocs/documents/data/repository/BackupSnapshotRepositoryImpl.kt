package com.rafaelpaula.beamdocs.documents.data.repository

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryDao
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import kotlinx.coroutines.withContext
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
    private val reminderDao: DocumentReminderDao,
    private val artifactRegistryDao: ArtifactRegistryDao,
    private val dispatchers: CoroutineDispatchers
) : BackupSnapshotRepository {

    override suspend fun snapshot(): BackupWorkspaceSnapshot = withContext(dispatchers.io) {
        database.withTransaction {
            val documents = documentsDao.getAllSnapshot()
            BackupWorkspaceSnapshot(
                documents = documents.map { it.toDomain() },
                folders = folderDao.getAllFoldersSnapshot().map { it.toDomain() },
                reminders = reminderDao.getCommittedSnapshot().map { it.toDomain() },
                documentArtifactRefs = documents.mapNotNull { document ->
                    val ref = ArtifactRefCodec.decodeOrNull(
                        raw = document.fileUri,
                        expectedKind = ArtifactKind.DOCUMENT_PDF
                    ) ?: artifactRegistryDao.getByOwner(
                        ownerType = "DOCUMENT_PDF",
                        ownerId = document.id.toString()
                    )?.let { entity ->
                        ArtifactRefCodec.decodeOrNull(
                            raw = "${entity.kind}:${entity.artifactId}",
                            expectedKind = ArtifactKind.DOCUMENT_PDF
                        )
                    }
                    ref?.let { document.id to ArtifactRefCodec.encode(it) }
                }.toMap()
            )
        }
    }
}
