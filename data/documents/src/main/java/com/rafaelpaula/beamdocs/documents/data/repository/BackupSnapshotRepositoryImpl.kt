package com.rafaelpaula.beamdocs.documents.data.repository

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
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
    private val pdfSelector: DocumentPdfSelector,
    private val artifactPaths: DocumentArtifactPaths,
    private val dispatchers: CoroutineDispatchers
) : BackupSnapshotRepository {

    override suspend fun snapshot(): BackupWorkspaceSnapshot = withContext(dispatchers.io) {
        database.withTransaction {
            val documents = documentsDao.getAllSnapshot()
            val revisions = documents.associate { document ->
                document.id to checkNotNull(pdfSelector.revisionSnapshot(document)) { "Document revision unavailable." }
            }
            BackupWorkspaceSnapshot(
                documents = documents.map { document ->
                    document.toDomain().copy(
                        pdfPath = artifactPaths.pdfPath(pdfSelector.storedPdf(document, DocumentPdfPurpose.PLAIN_BACKUP))
                    )
                },
                folders = folderDao.getAllFoldersSnapshot().map { it.toDomain() },
                reminders = reminderDao.getCommittedSnapshot().map { it.toDomain() },
                documentArtifactRefs = documents.associate { document ->
                    document.id to ArtifactRefCodec.encode(checkNotNull(pdfSelector.select(document, DocumentPdfPurpose.PLAIN_BACKUP)).ref)
                },
                documentRevisions = revisions,
                sourcePdfPaths = documents.filter { revisions.getValue(it.id).current != null }.mapNotNull { document ->
                    artifactPaths.pdfPath(pdfSelector.storedPdf(document, DocumentPdfPurpose.EDITOR))?.let { document.id to it }
                }.toMap()
            )
        }
    }
}
