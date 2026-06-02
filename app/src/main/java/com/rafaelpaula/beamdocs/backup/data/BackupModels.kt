package com.rafaelpaula.beamdocs.backup.data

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

data class BackupResult(
    val exported: Int,
    val skipped: Int,
    val failed: Int,
    val errorType: BackupErrorType? = null,
    val manifestUpdated: Boolean? = null
) {
    val hasIssues: Boolean = skipped > 0 || failed > 0 || manifestUpdated == false
}

enum class BackupErrorType {
    NO_FOLDER,
    ACCESS_LOST,
    ROOT_CREATE_FAILED,
    IO_FAILURE
}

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

internal data class BackupWriteDocument(
    val document: DocumentItem,
    val folderName: String?,
    val relativeFolder: String
)
