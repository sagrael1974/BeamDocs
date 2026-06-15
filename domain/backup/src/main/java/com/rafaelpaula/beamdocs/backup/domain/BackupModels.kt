package com.rafaelpaula.beamdocs.backup.domain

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

interface AutoRestoreSelectedRef {
    val sourceLabel: String
    val sourceType: RestoreBackupSourceType
    val manifestIdentity: String
    val backupUpdatedAt: Long
    val entryCount: Int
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

data class EncryptedBackupResult(
    val exported: Int,
    val skipped: Int,
    val error: EncryptedBackupError?
) {
    val hasIssues: Boolean = skipped > 0 || error != null
}

enum class EncryptedBackupError {
    EMPTY_LIBRARY,
    CREATE_FAILED,
    WRITE_FAILED
}

data class EncryptedRestoreResult(
    val restored: Int,
    val failed: Int,
    val error: EncryptedRestoreError?
) {
    val hasIssues: Boolean = failed > 0 || error != null
}

enum class EncryptedRestoreError {
    READ_FAILED,
    ARCHIVE_TOO_LARGE,
    INVALID_ARCHIVE,
    WRONG_PASSWORD,
    EMPTY_ARCHIVE,
    COMMIT_FAILED,
    RESTORE_FAILED
}
