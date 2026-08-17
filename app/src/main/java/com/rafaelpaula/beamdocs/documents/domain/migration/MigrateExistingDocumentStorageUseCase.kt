package com.rafaelpaula.beamdocs.documents.domain.migration

import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeFormat
import com.rafaelpaula.beamdocs.core.file.PreparedDocumentStorageMigration
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationStore
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentStorageLocation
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

            val locations = documentsRepository.getDocumentStorageLocations()
            plaintextLeftovers += resumePreparedMigrations(locations)

            locations.forEach { location ->
                // A registered artifact is moved by the materializer, never here: this migration
                // would have to write a path back into a column that holds a ref.
                if (location.isRegistryOwned) {
                    skipped += 1
                    return@forEach
                }
                val pdfPath = location.pdfPath
                if (pdfPath == null) {
                    failed += 1
                    return@forEach
                }

                // Migrate anything that is not yet v2: plaintext (legacy unencrypted) or a v1
                // envelope (slow StrongBox bulk crypto). See DOCUMENT_DECRYPTION_ENVELOPE_PLAN §4.1.
                val pdfNeedsMigration = migrationStore.formatVersion(pdfPath) != DocumentEnvelopeFormat.V2
                val thumbnailNeedsMigration = location.thumbnailPath.needsMigration()
                if (!pdfNeedsMigration && !thumbnailNeedsMigration) {
                    skipped += 1
                    return@forEach
                }

                val prepared = prepareMigration(
                    location = location,
                    pdfPath = pdfPath,
                    pdfNeedsMigration = pdfNeedsMigration,
                    thumbnailNeedsMigration = thumbnailNeedsMigration
                )
                if (prepared == null) {
                    failed += 1
                    return@forEach
                }

                migrationStore.savePreparedMigration(prepared)

                val updated = runCatching {
                    documentsRepository.updateDocumentStorage(
                        id = location.documentId,
                        fileUri = prepared.securePdfPath,
                        thumbnailUri = prepared.secureThumbnailPath ?: location.thumbnailPath.takeUnless {
                            thumbnailNeedsMigration
                        }
                    )
                }.isSuccess

                if (!updated) {
                    rollbackPreparedMigration(prepared)
                    failed += 1
                    return@forEach
                }

                migrationStore.markMigrationCommitted(location.documentId)

                if (!deleteCommittedPlaintext(prepared)) {
                    plaintextLeftovers += 1
                } else {
                    migrationStore.clearPreparedMigration(location.documentId)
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
        location: DocumentStorageLocation,
        pdfPath: String,
        pdfNeedsMigration: Boolean,
        thumbnailNeedsMigration: Boolean
    ): PreparedDocumentStorageMigration? {
        var securePdfPath = pdfPath
        var secureThumbnailPath = location.thumbnailPath

        if (pdfNeedsMigration) {
            when (val copy = migrationStore.createSecureMigrationCopy(pdfPath)) {
                SecureDocumentMigrationCopyResult.AlreadySecure -> Unit
                SecureDocumentMigrationCopyResult.SourceMissing,
                SecureDocumentMigrationCopyResult.Failed -> return null
                is SecureDocumentMigrationCopyResult.Created -> securePdfPath = copy.securePdfPath
            }
        }

        if (thumbnailNeedsMigration) {
            val plainThumbnailPath = requireNotNull(location.thumbnailPath)
            when (val copy = migrationStore.createSecureThumbnailMigrationCopy(plainThumbnailPath)) {
                SecureDocumentMigrationCopyResult.AlreadySecure -> Unit
                SecureDocumentMigrationCopyResult.SourceMissing -> secureThumbnailPath = null
                SecureDocumentMigrationCopyResult.Failed -> {
                    if (pdfNeedsMigration && securePdfPath != pdfPath) {
                        migrationStore.deleteSecureMigrationCopy(securePdfPath)
                    }
                    return null
                }
                is SecureDocumentMigrationCopyResult.Created -> secureThumbnailPath = copy.securePdfPath
            }
        }

        return PreparedDocumentStorageMigration(
            documentId = location.documentId,
            plainPdfPath = pdfPath,
            securePdfPath = securePdfPath,
            plainThumbnailPath = location.thumbnailPath?.takeIf { thumbnailNeedsMigration },
            secureThumbnailPath = secureThumbnailPath?.takeIf { thumbnailNeedsMigration },
            committed = false
        )
    }

    private fun resumePreparedMigrations(locations: List<DocumentStorageLocation>): Int {
        val locationsById = locations.associateBy { it.documentId }
        var plaintextLeftovers = 0

        migrationStore.loadPreparedMigrations().forEach { migration ->
            val current = locationsById[migration.documentId]
            // A journal entry for a registered document belongs to the materializer's world; neither
            // resuming nor rolling it back may touch an artifact this migration no longer owns.
            if (current != null && current.isRegistryOwned) return@forEach
            val currentPdfPath = current?.pdfPath
            if (currentPdfPath == null) {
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
                currentPdfPath == migration.securePdfPath ||
                migrationStore.isSecurePath(currentPdfPath)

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
