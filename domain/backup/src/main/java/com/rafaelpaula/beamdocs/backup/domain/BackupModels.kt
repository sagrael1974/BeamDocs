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

/**
 * A finished run counts every entry once: `restored + skipped + failed` is the entry count.
 * [followUpFailed] counts restored documents, not operations: a document whose folder could not be
 * restored or whose text recognition could not be queued exists and is readable, so it stays in
 * [restored] and is counted here once, whatever went wrong after its commit.
 */
data class AutoRestoreResult(
    val restored: Int,
    val skipped: Int,
    val failed: Int,
    val errorType: AutoRestoreErrorType? = null,
    val followUpFailed: Int = 0
) {
    val hasIssues: Boolean = skipped > 0 || failed > 0 || errorType != null || followUpFailed > 0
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

    /** More documents than one archive can hold. Distinct so the copy can say what to do. */
    TOO_MANY_DOCUMENTS,

    /** One document exceeds the per-entry format limit. */
    DOCUMENT_TOO_LARGE,

    /** The library does not fit in a single archive, or ran the process out of memory. */
    LIBRARY_TOO_LARGE,

    /** Not enough free cache space to materialize the documents one at a time. */
    NOT_ENOUGH_SPACE,

    /** The remembered backup folder is missing, or its permission was revoked. */
    FOLDER_UNAVAILABLE,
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
