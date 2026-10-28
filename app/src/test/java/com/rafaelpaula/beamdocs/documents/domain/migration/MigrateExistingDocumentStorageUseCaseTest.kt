package com.rafaelpaula.beamdocs.documents.domain.migration

import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeFormat
import com.rafaelpaula.beamdocs.core.file.PreparedDocumentStorageMigration
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationStore
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentStorageLocation
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrDerivedCacheWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MigrateExistingDocumentStorageUseCaseTest {
    @Test
    fun invoke_migratesPlainDocumentsAndThumbnailsAndSkipsAlreadySecurePaths() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(
                document(id = 1L, fileUri = "plain/one.pdf", thumbnailUri = "plain/one.jpg"),
                document(id = 2L, fileUri = "secure/two.bdpdf", thumbnailUri = "secure/two.bdthumb")
            )
        )
        val store = FakeMigrationStore(
            securePaths = setOf("secure/two.bdpdf", "secure/two.bdthumb"),
            copies = mapOf("plain/one.pdf" to SecureDocumentMigrationCopyResult.Created("plain/one.pdf", "secure/one.bdpdf")),
            thumbnailCopies = mapOf("plain/one.jpg" to SecureDocumentMigrationCopyResult.Created("plain/one.jpg", "secure/one.bdthumb"))
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 1, skipped = 1, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(listOf(StorageUpdate(1L, "secure/one.bdpdf", "secure/one.bdthumb")), repository.storageUpdates)
        assertEquals(listOf("plain/one.pdf", "plain/one.jpg"), store.deletedPlaintext)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun invoke_migratesLegacyV1DocumentsToV2() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(
                document(id = 3L, fileUri = "secure/legacy.bdpdf", thumbnailUri = "secure/legacy.bdthumb")
            )
        )
        val store = FakeMigrationStore(
            legacyV1Paths = setOf("secure/legacy.bdpdf", "secure/legacy.bdthumb"),
            copies = mapOf(
                "secure/legacy.bdpdf" to SecureDocumentMigrationCopyResult.Created("secure/legacy.bdpdf", "secure/legacy-v2.bdpdf")
            ),
            thumbnailCopies = mapOf(
                "secure/legacy.bdthumb" to SecureDocumentMigrationCopyResult.Created("secure/legacy.bdthumb", "secure/legacy-v2.bdthumb")
            )
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 1, skipped = 0, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(
            listOf(StorageUpdate(3L, "secure/legacy-v2.bdpdf", "secure/legacy-v2.bdthumb")),
            repository.storageUpdates
        )
        assertEquals(listOf("secure/legacy.bdpdf", "secure/legacy.bdthumb"), store.deletedPlaintext)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun invoke_usesStoredRefsInsteadOfDisplayThumbnailCachePaths() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(
                document(id = 1L, fileUri = "secure/one.bdpdf", thumbnailUri = "cache/readable-thumb.jpg")
            ),
            storedLocations = listOf(
                location(id = 1L, pdfPath = "secure/one.bdpdf", thumbnailPath = "secure/one.bdthumb")
            )
        )
        val store = FakeMigrationStore(
            securePaths = setOf("secure/one.bdpdf", "secure/one.bdthumb")
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 1, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(emptyList<String>(), store.createdThumbnailCopySources)
        assertEquals(emptyList<StorageUpdate>(), repository.storageUpdates)
    }

    @Test
    fun invoke_rollsBackSecureCopiesWhenDatabaseUpdateFails() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/one.pdf", thumbnailUri = "plain/one.jpg")),
            failStorageUpdatesForIds = setOf(1L)
        )
        val store = FakeMigrationStore(
            copies = mapOf("plain/one.pdf" to SecureDocumentMigrationCopyResult.Created("plain/one.pdf", "secure/one.bdpdf")),
            thumbnailCopies = mapOf("plain/one.jpg" to SecureDocumentMigrationCopyResult.Created("plain/one.jpg", "secure/one.bdthumb"))
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 0, failed = 1, plaintextLeftovers = 0), result)
        assertEquals(listOf("secure/one.bdpdf", "secure/one.bdthumb"), store.deletedSecureCopies)
        assertEquals(emptyList<String>(), store.deletedPlaintext)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun invoke_reportsPlaintextLeftoverWhenSourceDeleteFailsAfterDatabaseUpdate() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/one.pdf"))
        )
        val store = FakeMigrationStore(
            copies = mapOf("plain/one.pdf" to SecureDocumentMigrationCopyResult.Created("plain/one.pdf", "secure/one.bdpdf")),
            plaintextDeleteFailures = setOf("plain/one.pdf")
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 1, skipped = 0, failed = 0, plaintextLeftovers = 1), result)
        assertEquals(listOf(StorageUpdate(1L, "secure/one.bdpdf", null)), repository.storageUpdates)
        assertEquals(listOf("plain/one.pdf"), store.deletedPlaintext)
        assertEquals(true, store.preparedMigrations.single().committed)
    }

    @Test
    fun invoke_canResumeAfterPreviousDatabaseUpdate() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "secure/one.bdpdf"))
        )
        val store = FakeMigrationStore(securePaths = setOf("secure/one.bdpdf"))

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 1, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(emptyList<StorageUpdate>(), repository.storageUpdates)
        assertEquals(emptyList<String>(), store.createdCopySources)
    }

    @Test
    fun invoke_resumesCommittedJournalAndLeavesNoPlaintextForMigratedRecord() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "secure/one.bdpdf", thumbnailUri = "secure/one.bdthumb"))
        )
        val store = FakeMigrationStore(
            securePaths = setOf("secure/one.bdpdf", "secure/one.bdthumb"),
            preparedMigrations = mutableListOf(
                PreparedDocumentStorageMigration(
                    documentId = 1L,
                    plainPdfPath = "plain/one.pdf",
                    securePdfPath = "secure/one.bdpdf",
                    plainThumbnailPath = "plain/one.jpg",
                    secureThumbnailPath = "secure/one.bdthumb",
                    committed = true
                )
            )
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 1, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(listOf("plain/one.pdf", "plain/one.jpg"), store.deletedPlaintext)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun invoke_rollsBackPreparedJournalWhenDatabaseStillPointsAtLegacyRecord() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/one.pdf", thumbnailUri = "plain/one.jpg"))
        )
        val store = FakeMigrationStore(
            copies = mapOf("plain/one.pdf" to SecureDocumentMigrationCopyResult.Created("plain/one.pdf", "secure/retry.bdpdf")),
            thumbnailCopies = mapOf("plain/one.jpg" to SecureDocumentMigrationCopyResult.Created("plain/one.jpg", "secure/retry.bdthumb")),
            preparedMigrations = mutableListOf(
                PreparedDocumentStorageMigration(
                    documentId = 1L,
                    plainPdfPath = "plain/one.pdf",
                    securePdfPath = "secure/orphan.bdpdf",
                    plainThumbnailPath = "plain/one.jpg",
                    secureThumbnailPath = "secure/orphan.bdthumb",
                    committed = false
                )
            )
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 1, skipped = 0, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(
            listOf("secure/orphan.bdpdf", "secure/orphan.bdthumb"),
            store.deletedSecureCopies.take(2)
        )
        assertEquals(listOf(StorageUpdate(1L, "secure/retry.bdpdf", "secure/retry.bdthumb")), repository.storageUpdates)
    }

    @Test
    fun invoke_rollsBackPreparedJournalWhenRecordNoLongerExistsBeforeCommit() = runTest {
        val repository = FakeDocumentsRepository(documents = emptyList())
        val store = FakeMigrationStore(
            preparedMigrations = mutableListOf(
                PreparedDocumentStorageMigration(
                    documentId = 1L,
                    plainPdfPath = "plain/one.pdf",
                    securePdfPath = "secure/orphan.bdpdf",
                    plainThumbnailPath = "plain/one.jpg",
                    secureThumbnailPath = "secure/orphan.bdthumb",
                    committed = false
                )
            )
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 0, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(listOf("secure/orphan.bdpdf", "secure/orphan.bdthumb"), store.deletedSecureCopies)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun invoke_migratesResolvedRefPathExactlyLikeItsLegacyColumn() = runTest {
        val legacy = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/one.pdf", thumbnailUri = "plain/one.jpg"))
        )
        val resolvedRef = FakeDocumentsRepository(
            documents = emptyList(),
            storedLocations = listOf(location(id = 1L, pdfPath = "plain/one.pdf", thumbnailPath = "plain/one.jpg"))
        )
        val legacyStore = migrationStoreForPlainDocument()
        val resolvedStore = migrationStoreForPlainDocument()

        val legacyResult = MigrateExistingDocumentStorageUseCase(legacy, legacyStore)()
        val resolvedResult = MigrateExistingDocumentStorageUseCase(resolvedRef, resolvedStore)()

        assertEquals(legacyResult, resolvedResult)
        assertEquals(legacy.storageUpdates, resolvedRef.storageUpdates)
        assertEquals(legacyStore.deletedPlaintext, resolvedStore.deletedPlaintext)
    }

    @Test
    fun invoke_skipsRegistryOwnedDocumentWithoutTouchingItsArtifacts() = runTest {
        val repository = FakeDocumentsRepository(
            documents = emptyList(),
            storedLocations = listOf(
                location(
                    id = 1L,
                    pdfPath = "plain/one.pdf",
                    thumbnailPath = "plain/one.jpg",
                    isRegistryOwned = true
                )
            )
        )
        val store = migrationStoreForPlainDocument()

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 1, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(emptyList<StorageUpdate>(), repository.storageUpdates)
        assertEquals(emptyList<String>(), store.createdCopySources)
        assertEquals(emptyList<String>(), store.createdThumbnailCopySources)
        assertEquals(emptyList<String>(), store.deletedPlaintext)
    }

    @Test
    fun invoke_leavesPreparedJournalOfRegistryOwnedDocumentAlone() = runTest {
        val repository = FakeDocumentsRepository(
            documents = emptyList(),
            storedLocations = listOf(
                location(id = 1L, pdfPath = "plain/one.pdf", isRegistryOwned = true)
            )
        )
        val prepared = PreparedDocumentStorageMigration(
            documentId = 1L,
            plainPdfPath = "plain/one.pdf",
            securePdfPath = "secure/one.bdpdf",
            plainThumbnailPath = null,
            secureThumbnailPath = null,
            committed = false
        )
        val store = FakeMigrationStore(preparedMigrations = mutableListOf(prepared))

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 1, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(emptyList<String>(), store.deletedSecureCopies)
        assertEquals(emptyList<String>(), store.deletedPlaintext)
        assertEquals(listOf(prepared), store.preparedMigrations)
    }

    @Test
    fun invoke_countsMissingSourceAsFailureWithoutDatabaseChange() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/missing.pdf"))
        )
        val store = FakeMigrationStore(
            copies = mapOf("plain/missing.pdf" to SecureDocumentMigrationCopyResult.SourceMissing)
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 0, failed = 1, plaintextLeftovers = 0), result)
        assertEquals(emptyList<StorageUpdate>(), repository.storageUpdates)
    }

    @Test
    fun aCancellationAfterTheStorageWriteLandedKeepsEveryCopyAndTheJournal() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/one.pdf", thumbnailUri = "plain/one.jpg")),
            cancelAfterCommitForIds = setOf(1L)
        )
        val store = migrationStoreForPlainDocument()

        val cancellation = cancellationOf { MigrateExistingDocumentStorageUseCase(repository, store)() }

        assertNothingTheDatabaseNamesWasDeleted(repository, store)
        assertEquals(emptyList<String>(), store.deletedSecureCopies)
        assertEquals(emptyList<String>(), store.deletedPlaintext)
        assertEquals("the journal stays for the next run", listOf(1L), store.preparedMigrations.map { it.documentId })
        assertNotNull("the cancellation reaches the worker", cancellation)
    }

    @Test
    fun theNextRunFinishesAMigrationWhoseWriteLandedBeforeTheCancellation() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/one.pdf", thumbnailUri = "plain/one.jpg")),
            cancelAfterCommitForIds = setOf(1L)
        )
        val store = FakeMigrationStore(
            securePaths = setOf("secure/one.bdpdf", "secure/one.bdthumb"),
            copies = mapOf("plain/one.pdf" to SecureDocumentMigrationCopyResult.Created("plain/one.pdf", "secure/one.bdpdf")),
            thumbnailCopies = mapOf("plain/one.jpg" to SecureDocumentMigrationCopyResult.Created("plain/one.jpg", "secure/one.bdthumb"))
        )
        cancellationOf { MigrateExistingDocumentStorageUseCase(repository, store)() }

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertNothingTheDatabaseNamesWasDeleted(repository, store)
        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 1, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(emptyList<String>(), store.deletedSecureCopies)
        assertEquals(listOf("plain/one.pdf", "plain/one.jpg"), store.deletedPlaintext)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun aCancelledThumbnailOnlyMigrationKeepsTheNewThumbnailAndTheNextRunFinishesIt() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "secure/one.bdpdf", thumbnailUri = "plain/one.jpg")),
            cancelAfterCommitForIds = setOf(1L)
        )
        val store = FakeMigrationStore(
            securePaths = setOf("secure/one.bdpdf", "secure/one.bdthumb"),
            thumbnailCopies = mapOf("plain/one.jpg" to SecureDocumentMigrationCopyResult.Created("plain/one.jpg", "secure/one.bdthumb"))
        )

        val cancellation = cancellationOf { MigrateExistingDocumentStorageUseCase(repository, store)() }

        assertNothingTheDatabaseNamesWasDeleted(repository, store)
        assertEquals(emptyList<String>(), store.deletedSecureCopies)
        assertEquals(listOf(1L), store.preparedMigrations.map { it.documentId })
        assertNotNull(cancellation)

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertNothingTheDatabaseNamesWasDeleted(repository, store)
        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 1, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(listOf("plain/one.jpg"), store.deletedPlaintext)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun resumingAnUncommittedV1MigrationKeepsTheV1FileTheRowStillNames() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 3L, fileUri = "secure/legacy.bdpdf"))
        )
        val store = FakeMigrationStore(
            legacyV1Paths = setOf("secure/legacy.bdpdf"),
            preparedMigrations = mutableListOf(
                PreparedDocumentStorageMigration(
                    documentId = 3L,
                    plainPdfPath = "secure/legacy.bdpdf",
                    securePdfPath = "secure/legacy-v2.bdpdf",
                    plainThumbnailPath = null,
                    secureThumbnailPath = null,
                    committed = false
                )
            )
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertNothingTheDatabaseNamesWasDeleted(repository, store)
        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 0, failed = 1, plaintextLeftovers = 0), result)
        assertEquals(emptyList<String>(), store.deletedPlaintext)
        assertEquals(listOf("secure/legacy-v2.bdpdf"), store.deletedSecureCopies)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun resumingAnUncommittedThumbnailOnlyMigrationKeepsThePlainThumbnailTheRowStillNames() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "secure/one.bdpdf", thumbnailUri = "plain/one.jpg"))
        )
        val store = FakeMigrationStore(
            securePaths = setOf("secure/one.bdpdf"),
            preparedMigrations = mutableListOf(
                PreparedDocumentStorageMigration(
                    documentId = 1L,
                    plainPdfPath = "secure/one.bdpdf",
                    securePdfPath = "secure/one.bdpdf",
                    plainThumbnailPath = "plain/one.jpg",
                    secureThumbnailPath = "secure/orphan.bdthumb",
                    committed = false
                )
            )
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertNothingTheDatabaseNamesWasDeleted(repository, store)
        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 0, failed = 1, plaintextLeftovers = 0), result)
        assertEquals(emptyList<String>(), store.deletedPlaintext)
        assertEquals(listOf("secure/orphan.bdthumb"), store.deletedSecureCopies)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun aFailedStorageWriteThatLandedAnywayIsFinishedFromTheRowNotRolledBack() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/one.pdf", thumbnailUri = "plain/one.jpg")),
            failAfterCommitForIds = setOf(1L)
        )
        val store = migrationStoreForPlainDocument()

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertNothingTheDatabaseNamesWasDeleted(repository, store)
        assertEquals(DocumentStorageMigrationResult(migrated = 1, skipped = 0, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(emptyList<String>(), store.deletedSecureCopies)
        assertEquals(listOf("plain/one.pdf", "plain/one.jpg"), store.deletedPlaintext)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    @Test
    fun aFailedStorageWriteWhoseRowCannotBeReadBackKeepsEveryCopyAndTheJournal() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/one.pdf", thumbnailUri = "plain/one.jpg")),
            failStorageUpdatesForIds = setOf(1L),
            successfulLocationReads = 1
        )
        val store = migrationStoreForPlainDocument()

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 0, failed = 1, plaintextLeftovers = 0), result)
        assertEquals(emptyList<String>(), store.deletedSecureCopies)
        assertEquals(emptyList<String>(), store.deletedPlaintext)
        assertEquals(listOf(1L), store.preparedMigrations.map { it.documentId })
    }

    @Test
    fun aCommittedJournalWhoseRowStillNamesThePlaintextKeepsItAndTheEntry() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "plain/one.pdf", thumbnailUri = "plain/one.jpg"))
        )
        val journal = PreparedDocumentStorageMigration(
            documentId = 1L,
            plainPdfPath = "plain/one.pdf",
            securePdfPath = "secure/one.bdpdf",
            plainThumbnailPath = "plain/one.jpg",
            secureThumbnailPath = "secure/one.bdthumb",
            committed = true
        )
        val store = FakeMigrationStore(preparedMigrations = mutableListOf(journal))

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertNothingTheDatabaseNamesWasDeleted(repository, store)
        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 0, failed = 1, plaintextLeftovers = 1), result)
        assertEquals(emptyList<String>(), store.deletedPlaintext)
        assertEquals(listOf(journal), store.preparedMigrations)
    }

    @Test
    fun resumingAJournalWhoseRowMovedOnToAnotherEncryptedFileDropsThePlaintext() = runTest {
        val repository = FakeDocumentsRepository(
            documents = listOf(document(id = 1L, fileUri = "secure/other.bdpdf", thumbnailUri = "secure/other.bdthumb"))
        )
        val store = FakeMigrationStore(
            securePaths = setOf("secure/other.bdpdf", "secure/other.bdthumb"),
            preparedMigrations = mutableListOf(
                PreparedDocumentStorageMigration(
                    documentId = 1L,
                    plainPdfPath = "plain/one.pdf",
                    securePdfPath = "secure/one.bdpdf",
                    plainThumbnailPath = "plain/one.jpg",
                    secureThumbnailPath = "secure/one.bdthumb",
                    committed = false
                )
            )
        )

        val result = MigrateExistingDocumentStorageUseCase(repository, store)()

        assertEquals(DocumentStorageMigrationResult(migrated = 0, skipped = 1, failed = 0, plaintextLeftovers = 0), result)
        assertEquals(listOf("plain/one.pdf", "plain/one.jpg"), store.deletedPlaintext)
        assertEquals(emptyList<String>(), store.deletedSecureCopies)
        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.preparedMigrations)
    }

    private suspend fun cancellationOf(block: suspend () -> Unit): CancellationException? =
        try {
            block()
            null
        } catch (cancellation: CancellationException) {
            cancellation
        }

    private fun assertNothingTheDatabaseNamesWasDeleted(
        repository: FakeDocumentsRepository,
        store: FakeMigrationStore
    ) {
        val named = repository.namedPaths()
        assertEquals(
            "deleted although the database still names it",
            emptyList<String>(),
            (store.deletedPlaintext + store.deletedSecureCopies).filter { it in named }
        )
    }

    private fun migrationStoreForPlainDocument(): FakeMigrationStore = FakeMigrationStore(
        copies = mapOf(
            "plain/one.pdf" to SecureDocumentMigrationCopyResult.Created("plain/one.pdf", "secure/one.bdpdf")
        ),
        thumbnailCopies = mapOf(
            "plain/one.jpg" to SecureDocumentMigrationCopyResult.Created("plain/one.jpg", "secure/one.bdthumb")
        )
    )

    private fun location(
        id: Long,
        pdfPath: String?,
        thumbnailPath: String? = null,
        isRegistryOwned: Boolean = false
    ): DocumentStorageLocation =
        DocumentStorageLocation(
            documentId = id,
            pdfPath = pdfPath,
            thumbnailPath = thumbnailPath,
            isRegistryOwned = isRegistryOwned
        )

    private fun document(id: Long, fileUri: String, thumbnailUri: String? = null): DocumentItem =
        DocumentItem(
            id = id,
            fileName = "Document $id.pdf",
            fileUri = fileUri,
            pdfPath = fileUri,
            thumbnailUri = thumbnailUri,
            createdAt = id,
            pageCount = 1
        )

    private class FakeMigrationStore(
        private val securePaths: Set<String> = emptySet(),
        private val legacyV1Paths: Set<String> = emptySet(),
        private val copies: Map<String, SecureDocumentMigrationCopyResult> = emptyMap(),
        private val thumbnailCopies: Map<String, SecureDocumentMigrationCopyResult> = emptyMap(),
        private val plaintextDeleteFailures: Set<String> = emptySet(),
        val preparedMigrations: MutableList<PreparedDocumentStorageMigration> = mutableListOf()
    ) : SecureDocumentMigrationStore {
        val createdCopySources = mutableListOf<String>()
        val createdThumbnailCopySources = mutableListOf<String>()
        val deletedPlaintext = mutableListOf<String>()
        val deletedSecureCopies = mutableListOf<String>()

        // As `DocumentEnvelopeCipher.isEncrypted`: a v1 envelope is encrypted too, only not yet v2.
        override fun isSecurePath(path: String): Boolean = path in securePaths || path in legacyV1Paths

        override fun formatVersion(path: String): DocumentEnvelopeFormat = when {
            path in securePaths -> DocumentEnvelopeFormat.V2
            path in legacyV1Paths -> DocumentEnvelopeFormat.V1
            else -> DocumentEnvelopeFormat.PLAINTEXT
        }

        override fun createSecureMigrationCopy(plainPdfPath: String): SecureDocumentMigrationCopyResult {
            createdCopySources += plainPdfPath
            return copies[plainPdfPath] ?: SecureDocumentMigrationCopyResult.Failed
        }

        override fun createSecureThumbnailMigrationCopy(plainThumbnailPath: String): SecureDocumentMigrationCopyResult {
            createdThumbnailCopySources += plainThumbnailPath
            return thumbnailCopies[plainThumbnailPath] ?: SecureDocumentMigrationCopyResult.Failed
        }

        override fun deleteMigratedPlaintext(plainPdfPath: String): Boolean {
            deletedPlaintext += plainPdfPath
            return plainPdfPath !in plaintextDeleteFailures
        }

        override fun deleteSecureMigrationCopy(securePdfPath: String) {
            deletedSecureCopies += securePdfPath
        }

        override fun loadPreparedMigrations(): List<PreparedDocumentStorageMigration> =
            preparedMigrations.toList()

        override fun savePreparedMigration(migration: PreparedDocumentStorageMigration) {
            preparedMigrations.removeAll { it.documentId == migration.documentId }
            preparedMigrations += migration
        }

        override fun markMigrationCommitted(documentId: Long) {
            preparedMigrations.replaceAll { migration ->
                if (migration.documentId == documentId) migration.copy(committed = true) else migration
            }
        }

        override fun clearPreparedMigration(documentId: Long) {
            preparedMigrations.removeAll { it.documentId == documentId }
        }
    }

    private class FakeDocumentsRepository(
        private val documents: List<DocumentItem>,
        private val storedLocations: List<DocumentStorageLocation> = documents.map { item ->
            DocumentStorageLocation(
                documentId = item.id,
                pdfPath = item.currentPdfPath,
                thumbnailPath = item.thumbnailUri,
                isRegistryOwned = false
            )
        },
        private val failStorageUpdatesForIds: Set<Long> = emptySet(),
        /** The write lands, then the caller's cancellation is reported, as `withContext` can. */
        private val cancelAfterCommitForIds: Set<Long> = emptySet(),
        /** The write lands, then an ordinary failure is reported: the caller cannot know it landed. */
        private val failAfterCommitForIds: Set<Long> = emptySet(),
        /** Location reads after this many fail. */
        private val successfulLocationReads: Int = Int.MAX_VALUE
    ) : DocumentsRepository {
        val storageUpdates = mutableListOf<StorageUpdate>()
        private val rows = storedLocations.toMutableList()
        private var locationReads = 0

        /** What the database names now, after every write that landed. */
        fun namedPaths(): Set<String> = rows.flatMap { listOfNotNull(it.pdfPath, it.thumbnailPath) }.toSet()

        override fun getDocuments(): Flow<List<DocumentItem>> = flowOf(documents)
        override suspend fun getDocumentStorageLocations(): List<DocumentStorageLocation> {
            locationReads += 1
            if (locationReads > successfulLocationReads) error("location_read_failed")
            return rows.toList()
        }
        override suspend fun getDocument(id: Long): DocumentItem? = null
        override fun getDocumentFlow(id: Long): Flow<DocumentItem?> = flowOf(null)
        override suspend fun getReadyOcrLayoutJson(id: Long): String? = null
        override suspend fun repairThumbnails(): Int = unsupported()
        override suspend fun saveDocument(
            fileName: String,
            fileUri: String,
            thumbnailUri: String?,
            pageCount: Int,
            fileSizeBytes: Long?,
            requiresSignature: Boolean,
            sourceType: String,
            isPending: Boolean
        ): Long = unsupported()
        override suspend fun saveRestoredDocumentsAtomically(documents: List<RestoredDocumentWrite>): List<Long> =
            unsupported()
        override suspend fun renameDocument(id: Long, newName: String): Unit = unsupported()
        override suspend fun renameDocumentWithNameSource(
            id: Long,
            newName: String,
            nameSource: DocumentNameSource
        ): Unit = unsupported()
        override suspend fun updateDocumentNameSource(id: Long, nameSource: DocumentNameSource): Unit = unsupported()
        override suspend fun deleteDocument(id: Long): Unit = unsupported()
        override suspend fun deleteDocuments(ids: Collection<Long>): Unit = unsupported()
        override suspend fun getExpiredPendingDraftIds(cutoffMillis: Long): List<Long> = unsupported()
        override suspend fun deleteExpiredPendingDraft(id: Long, cutoffMillis: Long): Boolean = unsupported()
        override suspend fun cleanupExpiredCaches(): Unit = unsupported()
        override suspend fun commitPendingDocument(id: Long): Unit = unsupported()
        override suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus): Unit = unsupported()
        override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?): Unit = unsupported()
        override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean): Unit = unsupported()
        override suspend fun updateFavorite(id: Long, isFavorite: Boolean): Unit = unsupported()
        override suspend fun updateDocumentStorage(id: Long, fileUri: String, thumbnailUri: String?) {
            if (id in failStorageUpdatesForIds) error("update_failed")
            storageUpdates += StorageUpdate(id, fileUri, thumbnailUri)
            rows.replaceAll { row ->
                if (row.documentId == id) row.copy(pdfPath = fileUri, thumbnailPath = thumbnailUri) else row
            }
            if (id in cancelAfterCommitForIds) throw CancellationException("cancelled_after_commit")
            if (id in failAfterCommitForIds) error("update_outcome_unknown")
        }
        override fun getDocumentsByFolder(folderId: Long?): Flow<List<DocumentItem>> = unsupported()
        override suspend fun getDocumentCountByFolder(folderId: Long): Int = unsupported()
        override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?): Unit = unsupported()
        override suspend fun updateOcrSuccessWithAnalysis(
            id: Long,
            text: String,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int,
            suggestedNameBasis: SuggestedNameBasis?
        ): Unit = unsupported()
        override suspend fun updateOcrSuccessWithArtifact(
            id: Long,
            text: String,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int,
            suggestedNameBasis: SuggestedNameBasis?,
            artifact: OcrArtifactWrite,
            derivedCache: OcrDerivedCacheWrite?
        ): Unit = unsupported()
        override suspend fun updateDocumentAnalysis(
            id: Long,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int
        ): Unit = unsupported()

        private fun unsupported(): Nothing = throw UnsupportedOperationException("Not used in this test")
    }

    private data class StorageUpdate(
        val id: Long,
        val fileUri: String,
        val thumbnailUri: String?
    )
}
