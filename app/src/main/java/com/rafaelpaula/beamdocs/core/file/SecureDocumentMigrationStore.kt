package com.rafaelpaula.beamdocs.core.file

interface SecureDocumentMigrationStore {
    fun isSecurePath(path: String): Boolean

    fun createSecureMigrationCopy(plainPdfPath: String): SecureDocumentMigrationCopyResult

    fun deleteMigratedPlaintext(plainPdfPath: String): Boolean

    fun deleteSecureMigrationCopy(securePdfPath: String)
}

sealed interface SecureDocumentMigrationCopyResult {
    data class Created(
        val plainPdfPath: String,
        val securePdfPath: String
    ) : SecureDocumentMigrationCopyResult

    data object AlreadySecure : SecureDocumentMigrationCopyResult
    data object SourceMissing : SecureDocumentMigrationCopyResult
    data object Failed : SecureDocumentMigrationCopyResult
}
