package com.rafaelpaula.beamdocs.backup.domain

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot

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
    val reminders: List<DocumentReminder>,
    /**
     * Persistent PDF artifact refs keyed by document id. This carries opaque stable identities into
     * a current-format archive; absent entries deliberately fall back to legacy archive-local refs.
     */
    val documentArtifactRefs: Map<Long, String> = emptyMap(),
    val documentRevisions: Map<Long, DocumentRevisionSnapshot> = emptyMap(),
    /**
     * Readable source PDF paths of edited documents, keyed by document id, resolved in the same
     * transaction. A document whose source is current has none: its current PDF is its source.
     */
    val sourcePdfPaths: Map<Long, String> = emptyMap(),
    /** DQ10 group B (BK2b), read in the same transaction. */
    val learning: BackupLearningSnapshot = BackupLearningSnapshot()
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
