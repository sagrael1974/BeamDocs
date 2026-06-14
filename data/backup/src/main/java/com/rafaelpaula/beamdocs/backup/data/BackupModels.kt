package com.rafaelpaula.beamdocs.backup.data

import android.net.Uri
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

data class AutoRestorePreview(
    val selectedRef: AutoRestoreSelectedRef,
    val restorableCount: Int,
    val missingCount: Int,
    val invalidCount: Int,
    val conflictCount: Int,
    val folderNames: List<String>
) {
    val skippedCount: Int = missingCount + invalidCount + conflictCount
}

class AutoRestoreSelectedRef internal constructor(
    val sourceLabel: String,
    val sourceType: RestoreBackupSourceType,
    val manifestIdentity: String,
    val manifestUri: Uri,
    val sourceFolderUri: Uri,
    val backupUpdatedAt: Long,
    internal val entries: List<AutoRestoreValidEntry>
) {
    val entryCount: Int = entries.size

    companion object {
        fun emptyForPreview(
            sourceLabel: String,
            sourceType: RestoreBackupSourceType,
            manifestIdentity: String,
            manifestUri: Uri,
            sourceFolderUri: Uri,
            backupUpdatedAt: Long
        ): AutoRestoreSelectedRef =
            AutoRestoreSelectedRef(
                sourceLabel = sourceLabel,
                sourceType = sourceType,
                manifestIdentity = manifestIdentity,
                manifestUri = manifestUri,
                sourceFolderUri = sourceFolderUri,
                backupUpdatedAt = backupUpdatedAt,
                entries = emptyList()
            )
    }
}

enum class RestoreBackupSourceType {
    AUTO,
    MANUAL
}

data class AutoRestoreResult(
    val restored: Int,
    val skipped: Int,
    val failed: Int,
    val errorType: AutoRestoreErrorType? = null
) {
    val hasIssues: Boolean = skipped > 0 || failed > 0 || errorType != null
}

enum class AutoRestoreErrorType {
    NO_MANIFEST,
    ACCESS_LOST,
    MANIFEST_CHANGED,
    IO_FAILURE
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
