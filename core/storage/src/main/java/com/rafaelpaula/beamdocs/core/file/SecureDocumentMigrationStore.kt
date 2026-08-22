package com.rafaelpaula.beamdocs.core.file

interface SecureDocumentMigrationStore {
    fun isSecurePath(path: String): Boolean

    /** On-disk envelope format of the artifact at [path] (drives v1->v2 upgrade decisions). */
    fun formatVersion(path: String): DocumentEnvelopeFormat

    fun createSecureMigrationCopy(plainPdfPath: String): SecureDocumentMigrationCopyResult

    fun createSecureThumbnailMigrationCopy(plainThumbnailPath: String): SecureDocumentMigrationCopyResult

    fun deleteMigratedPlaintext(plainPdfPath: String): Boolean

    fun deleteSecureMigrationCopy(securePdfPath: String)

    fun loadPreparedMigrations(): List<PreparedDocumentStorageMigration>

    fun savePreparedMigration(migration: PreparedDocumentStorageMigration)

    fun markMigrationCommitted(documentId: Long)

    fun clearPreparedMigration(documentId: Long)
}

data class PreparedDocumentStorageMigration(
    val documentId: Long,
    val plainPdfPath: String,
    val securePdfPath: String,
    val plainThumbnailPath: String?,
    val secureThumbnailPath: String?,
    val committed: Boolean
)

sealed interface SecureDocumentMigrationCopyResult {
    data class Created(
        val plainPdfPath: String,
        val securePdfPath: String
    ) : SecureDocumentMigrationCopyResult

    data object AlreadySecure : SecureDocumentMigrationCopyResult
    data object SourceMissing : SecureDocumentMigrationCopyResult
    data object Failed : SecureDocumentMigrationCopyResult
}
