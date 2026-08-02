package com.rafaelpaula.beamdocs.documents.domain.migration

import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeFormat
import com.rafaelpaula.beamdocs.core.file.PreparedDocumentStorageMigration
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationStore
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class MigrateExistingDocumentStorageUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val migrationStore: SecureDocumentMigrationStore
) {
    suspend operator fun invoke(): DocumentStorageMigrationResult =
        withContext(Dispatchers.IO) {
            var migrated = 0
            var skipped = 0
            var failed = 0
            var plaintextLeftovers = 0

            val documents = documentsRepository.getStoredDocumentsSnapshot()
            plaintextLeftovers += resumePreparedMigrations(documents)

            documents.forEach { document ->
                // Migrate anything that is not yet v2: plaintext (legacy unencrypted) or a v1
                // envelope (slow StrongBox bulk crypto). See DOCUMENT_DECRYPTION_ENVELOPE_PLAN §4.1.
                val pdfNeedsMigration = migrationStore.formatVersion(document.fileUri) != DocumentEnvelopeFormat.V2
                val thumbnailNeedsMigration = document.thumbnailUri.needsMigration()
                if (!pdfNeedsMigration && !thumbnailNeedsMigration) {
                    skipped += 1
                    return@forEach
                }

                val prepared = prepareMigration(document, pdfNeedsMigration, thumbnailNeedsMigration)
                if (prepared == null) {
                    failed += 1
                    return@forEach
                }

                migrationStore.savePreparedMigration(prepared)

                val updated = runCatching {
                    documentsRepository.updateDocumentStorage(
                        id = document.id,
                        fileUri = prepared.securePdfPath,
                        thumbnailUri = prepared.secureThumbnailPath ?: document.thumbnailUri.takeUnless {
                            thumbnailNeedsMigration
                        }
                    )
                }.isSuccess

                if (!updated) {
                    rollbackPreparedMigration(prepared)
                    failed += 1
                    return@forEach
                }

                migrationStore.markMigrationCommitted(document.id)

                if (!deleteCommittedPlaintext(prepared)) {
                    plaintextLeftovers += 1
                } else {
                    migrationStore.clearPreparedMigration(document.id)
                }
                migrated += 1
            }

            DocumentStorageMigrationResult(
                migrated = migrated,
                skipped = skipped,
                failed = failed,
                plaintextLeftovers = plaintextLeftovers
            )
        }

    private fun String?.needsMigration(): Boolean =
        !isNullOrBlank() && migrationStore.formatVersion(this) != DocumentEnvelopeFormat.V2

    private fun prepareMigration(
        document: DocumentItem,
        pdfNeedsMigration: Boolean,
        thumbnailNeedsMigration: Boolean
    ): PreparedDocumentStorageMigration? {
        var securePdfPath = document.fileUri
        var secureThumbnailPath = document.thumbnailUri

        if (pdfNeedsMigration) {
            when (val copy = migrationStore.createSecureMigrationCopy(document.fileUri)) {
                SecureDocumentMigrationCopyResult.AlreadySecure -> Unit
                SecureDocumentMigrationCopyResult.SourceMissing,
                SecureDocumentMigrationCopyResult.Failed -> return null
                is SecureDocumentMigrationCopyResult.Created -> securePdfPath = copy.securePdfPath
            }
        }

        if (thumbnailNeedsMigration) {
            val plainThumbnailPath = requireNotNull(document.thumbnailUri)
            when (val copy = migrationStore.createSecureThumbnailMigrationCopy(plainThumbnailPath)) {
                SecureDocumentMigrationCopyResult.AlreadySecure -> Unit
                SecureDocumentMigrationCopyResult.SourceMissing -> secureThumbnailPath = null
                SecureDocumentMigrationCopyResult.Failed -> {
                    if (pdfNeedsMigration && securePdfPath != document.fileUri) {
                        migrationStore.deleteSecureMigrationCopy(securePdfPath)
                    }
                    return null
                }
                is SecureDocumentMigrationCopyResult.Created -> secureThumbnailPath = copy.securePdfPath
            }
        }

        return PreparedDocumentStorageMigration(
            documentId = document.id,
            plainPdfPath = document.fileUri,
            securePdfPath = securePdfPath,
            plainThumbnailPath = document.thumbnailUri?.takeIf { thumbnailNeedsMigration },
            secureThumbnailPath = secureThumbnailPath?.takeIf { thumbnailNeedsMigration },
            committed = false
        )
    }

    private fun resumePreparedMigrations(documents: List<DocumentItem>): Int {
        val documentsById = documents.associateBy { it.id }
        var plaintextLeftovers = 0

        migrationStore.loadPreparedMigrations().forEach { migration ->
            val currentDocument = documentsById[migration.documentId]
            if (currentDocument == null) {
                if (migration.committed) {
                    if (!deleteCommittedPlaintext(migration)) {
                        plaintextLeftovers += 1
                    } else {
                        migrationStore.clearPreparedMigration(migration.documentId)
                    }
                } else {
                    rollbackPreparedMigration(migration)
                }
                return@forEach
            }

            val committed = migration.committed ||
                currentDocument.fileUri == migration.securePdfPath ||
                migrationStore.isSecurePath(currentDocument.fileUri)

            if (committed) {
                if (!deleteCommittedPlaintext(migration)) {
                    plaintextLeftovers += 1
                } else {
                    migrationStore.clearPreparedMigration(migration.documentId)
                }
            } else {
                rollbackPreparedMigration(migration)
            }
        }

        return plaintextLeftovers
    }

    private fun deleteCommittedPlaintext(migration: PreparedDocumentStorageMigration): Boolean {
        val pdfDeleted = if (migration.plainPdfPath != migration.securePdfPath) {
            migrationStore.deleteMigratedPlaintext(migration.plainPdfPath)
        } else {
            true
        }
        val thumbnailDeleted = migration.plainThumbnailPath
            ?.takeIf { it != migration.secureThumbnailPath }
            ?.let(migrationStore::deleteMigratedPlaintext)
            ?: true

        return pdfDeleted && thumbnailDeleted
    }

    private fun rollbackPreparedMigration(migration: PreparedDocumentStorageMigration) {
        if (migration.plainPdfPath != migration.securePdfPath) {
            migrationStore.deleteSecureMigrationCopy(migration.securePdfPath)
        }
        migration.secureThumbnailPath
            ?.takeIf { it != migration.plainThumbnailPath }
            ?.let(migrationStore::deleteSecureMigrationCopy)
        migrationStore.clearPreparedMigration(migration.documentId)
    }
}

data class DocumentStorageMigrationResult(
    val migrated: Int,
    val skipped: Int,
    val failed: Int,
    val plaintextLeftovers: Int
) {
    val hasIssues: Boolean = failed > 0 || plaintextLeftovers > 0
}
