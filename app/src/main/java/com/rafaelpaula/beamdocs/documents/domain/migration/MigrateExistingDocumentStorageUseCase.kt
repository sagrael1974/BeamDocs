package com.rafaelpaula.beamdocs.documents.domain.migration

import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeFormat
import com.rafaelpaula.beamdocs.core.file.PreparedDocumentStorageMigration
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationStore
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentStorageLocation
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.CancellationException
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

                val written = location.copy(
                    pdfPath = prepared.securePdfPath,
                    thumbnailPath = prepared.secureThumbnailPath ?: location.thumbnailPath.takeUnless {
                        thumbnailNeedsMigration
                    }
                )
                val updated = try {
                    documentsRepository.updateDocumentStorage(
                        id = location.documentId,
                        fileUri = prepared.securePdfPath,
                        thumbnailUri = written.thumbnailPath
                    )
                    true
                } catch (cancellation: CancellationException) {
                    // Room reports the worker's cancellation even after this write committed, so the
                    // row may already name the new copies. Both sides and the journal entry stay; the
                    // next run settles them against the row.
                    throw cancellation
                } catch (_: Throwable) {
                    false
                }

                if (!updated) {
                    // An ordinary failure does not say whether the write landed either; only the row
                    // does. A row that cannot be read back leaves everything for the next run.
                    val rows = try {
                        documentsRepository.getDocumentStorageLocations()
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Throwable) {
                        null
                    }
                    if (rows == null) {
                        failed += 1
                        return@forEach
                    }
                    when (settle(prepared, rows.firstOrNull { it.documentId == location.documentId })) {
                        Settlement.COMMITTED -> migrated += 1
                        Settlement.COMMITTED_WITH_LEFTOVER -> {
                            migrated += 1
                            plaintextLeftovers += 1
                        }
                        Settlement.ROLLED_BACK -> failed += 1
                    }
                    return@forEach
                }

                migrationStore.markMigrationCommitted(location.documentId)

                if (!deleteCommittedPlaintext(prepared, written)) {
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
            when (settle(migration, current)) {
                Settlement.COMMITTED_WITH_LEFTOVER -> plaintextLeftovers += 1
                Settlement.COMMITTED, Settlement.ROLLED_BACK -> Unit
            }
        }

        return plaintextLeftovers
    }

    /**
     * Settles a prepared migration from what the row names now, never from how a write ended: Room
     * reports a cancellation after the write committed. [current] is `null` when the row is gone, so
     * neither side is named. A file the row names is never deleted: rollback runs only when the row
     * names neither copy, and a source the row still names stays, with its journal entry.
     */
    private fun settle(
        migration: PreparedDocumentStorageMigration,
        current: DocumentStorageLocation?
    ): Settlement {
        val live = if (current == null) migration.committed else migration.isLiveIn(current)
        if (live) {
            if (!deleteCommittedPlaintext(migration, current)) return Settlement.COMMITTED_WITH_LEFTOVER
            migrationStore.clearPreparedMigration(migration.documentId)
            return Settlement.COMMITTED
        }
        rollbackPreparedMigration(migration)
        return Settlement.ROLLED_BACK
    }

    /**
     * Whether the row already names this migration's copies. Each moved artifact is checked on its
     * own: a thumbnail-only migration keeps the PDF path, and a v1 source is encrypted as well, so
     * neither "the PDF path did not change" nor "the PDF is encrypted" says the write landed.
     */
    private fun PreparedDocumentStorageMigration.isLiveIn(current: DocumentStorageLocation): Boolean {
        if (committed) return true
        if (movesPdf && current.pdfPath == securePdfPath) return true
        if (movesThumbnail && current.thumbnailPath == secureThumbnailPath) return true
        // A row that moved on to another encrypted file names neither side of this migration.
        val namesASource = current.pdfPath == plainPdfPath ||
            (movesThumbnail && current.thumbnailPath == plainThumbnailPath)
        return !namesASource && current.pdfPath?.let(migrationStore::isSecurePath) == true
    }

    private val PreparedDocumentStorageMigration.movesPdf: Boolean
        get() = plainPdfPath != securePdfPath

    private val PreparedDocumentStorageMigration.movesThumbnail: Boolean
        get() = plainThumbnailPath != null && plainThumbnailPath != secureThumbnailPath

    private fun DocumentStorageLocation?.names(path: String): Boolean =
        this != null && (pdfPath == path || thumbnailPath == path)

    private fun deleteCommittedPlaintext(
        migration: PreparedDocumentStorageMigration,
        current: DocumentStorageLocation?
    ): Boolean {
        val pdfDeleted = if (migration.movesPdf) {
            !current.names(migration.plainPdfPath) &&
                migrationStore.deleteMigratedPlaintext(migration.plainPdfPath)
        } else {
            true
        }
        val thumbnailDeleted = migration.plainThumbnailPath
            ?.takeIf { it != migration.secureThumbnailPath }
            ?.let { plain -> !current.names(plain) && migrationStore.deleteMigratedPlaintext(plain) }
            ?: true

        return pdfDeleted && thumbnailDeleted
    }

    /** Only reached when the row names neither copy: [isLiveIn] is the confirmation. */
    private fun rollbackPreparedMigration(migration: PreparedDocumentStorageMigration) {
        if (migration.movesPdf) {
            migrationStore.deleteSecureMigrationCopy(migration.securePdfPath)
        }
        migration.secureThumbnailPath
            ?.takeIf { it != migration.plainThumbnailPath }
            ?.let(migrationStore::deleteSecureMigrationCopy)
        migrationStore.clearPreparedMigration(migration.documentId)
    }

    private enum class Settlement { COMMITTED, COMMITTED_WITH_LEFTOVER, ROLLED_BACK }
}

data class DocumentStorageMigrationResult(
    val migrated: Int,
    val skipped: Int,
    val failed: Int,
    val plaintextLeftovers: Int
) {
    val hasIssues: Boolean = failed > 0 || plaintextLeftovers > 0
}
