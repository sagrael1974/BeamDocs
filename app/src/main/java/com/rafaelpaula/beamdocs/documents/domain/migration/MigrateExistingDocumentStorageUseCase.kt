package com.rafaelpaula.beamdocs.documents.domain.migration

import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationStore
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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

            documentsRepository.getDocuments().first().forEach { document ->
                if (migrationStore.isSecurePath(document.fileUri)) {
                    skipped += 1
                    return@forEach
                }

                when (val copy = migrationStore.createSecureMigrationCopy(document.fileUri)) {
                    SecureDocumentMigrationCopyResult.AlreadySecure -> skipped += 1
                    SecureDocumentMigrationCopyResult.SourceMissing,
                    SecureDocumentMigrationCopyResult.Failed -> failed += 1
                    is SecureDocumentMigrationCopyResult.Created -> {
                        val updated = runCatching {
                            documentsRepository.updateDocumentStorage(
                                id = document.id,
                                fileUri = copy.securePdfPath,
                                thumbnailUri = document.thumbnailUri
                            )
                        }.isSuccess

                        if (!updated) {
                            migrationStore.deleteSecureMigrationCopy(copy.securePdfPath)
                            failed += 1
                            return@forEach
                        }

                        if (!migrationStore.deleteMigratedPlaintext(copy.plainPdfPath)) {
                            plaintextLeftovers += 1
                        }
                        migrated += 1
                    }
                }
            }

            DocumentStorageMigrationResult(
                migrated = migrated,
                skipped = skipped,
                failed = failed,
                plaintextLeftovers = plaintextLeftovers
            )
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
