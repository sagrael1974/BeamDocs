package com.rafaelpaula.beamdocs.backup.data

import android.net.Uri
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem

internal const val BACKUP_SCHEMA_VERSION = 1
internal const val BACKUP_MIME_TYPE_PDF = "application/pdf"
internal const val BACKUP_MIME_TYPE_JSON = "application/json"

data class BackupSnapshot(
    val sessionId: String,
    val backupType: String,
    val createdAt: Long,
    val appVersion: String,
    val documents: List<DocumentItem>,
    val folders: List<FolderItem>
)

data class AutoBackupDocument(
    val document: DocumentItem,
    val folderName: String?,
    val createdAt: Long,
    val appVersion: String
)

internal class DataAutoRestoreSelectedRef(
    override val sourceLabel: String,
    override val sourceType: RestoreBackupSourceType,
    override val manifestIdentity: String,
    val manifestUri: Uri,
    val sourceFolderUri: Uri,
    override val backupUpdatedAt: Long,
    internal val entries: List<AutoRestoreValidEntry>
) : AutoRestoreSelectedRef {
    override val entryCount: Int = entries.size
}

internal data class AutoRestoreManifestCandidate(
    val sourceType: RestoreBackupSourceType,
    val sourceLabel: String,
    val updatedAt: Long,
    val entries: List<BackupManifestDocument>,
    val manifestUri: Uri,
    val identity: String
)

internal data class AutoRestoreValidEntry(
    val manifestDocument: BackupManifestDocument,
    val pdfUri: Uri
)

internal data class BackupManifestDocument(
    val documentId: Long,
    val folderId: Long?,
    val folderName: String?,
    val relativePath: String,
    val backupFileName: String,
    val mimeType: String,
    val byteSize: Long,
    val createdAt: Long,
    val backedUpAt: Long
)

internal data class AutoBackupManifest(
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val appVersion: String,
    val month: String,
    val createdAt: Long,
    val updatedAt: Long,
    val latestRestorableEntries: List<BackupManifestDocument>
)

internal data class AutoBackupManifestWriteResult(
    val writeSuccess: Boolean,
    val displayName: String,
    val manifestUri: Uri?
)

internal data class BackupWriteDocument(
    val document: DocumentItem,
    val folderName: String?,
    val relativeFolder: String
)
