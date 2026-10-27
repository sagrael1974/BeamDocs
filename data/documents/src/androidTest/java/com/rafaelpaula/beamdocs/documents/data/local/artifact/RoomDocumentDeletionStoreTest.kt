package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionCommit
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionPrecondition
import com.rafaelpaula.beamdocs.documents.data.artifact.LegacyArtifactDeleteIntent
import com.rafaelpaula.beamdocs.documents.data.artifact.TypedArtifactDeletion
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The half of the deletion that only SQLite can prove: that the registry transition, the journal
 * rows, the legacy intents and the document row all land in one transaction.
 *
 * The state a crash may leave behind is the point of the whole protocol, and a fake database cannot
 * demonstrate it. Every case here writes real rows and then asks the database what survived.
 */
@RunWith(AndroidJUnit4::class)
class RoomDocumentDeletionStoreTest {

    private lateinit var database: AppDatabase
    private lateinit var store: RoomDocumentDeletionStore

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        store = RoomDocumentDeletionStore(
            database = database,
            documentsDao = database.documentsDao(),
            registry = RoomArtifactRegistry(
                dao = database.artifactRegistryDao(),
                dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
            ),
            journalDao = database.artifactCommitJournalDao(),
            intentDao = database.legacyArtifactDeleteIntentDao(),
            clock = { NOW }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    /**
     * Most cases here are about one document. The store takes a batch, so they say so once here
     * rather than wrapping every commit at the call site.
     */
    private suspend fun commitOneDeletion(commit: DocumentDeletionCommit) =
        store.commitDeletion(listOf(commit))

    private suspend fun fingerprintOf(documentId: Long): Any =
        requireNotNull(database.documentsDao().getById(documentId)).artifactFingerprint()

    @Test
    fun aRowThatChangedSinceItsSnapshotWritesNothing() = runBlocking {
        val ref = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val documentId = insertDocument(ref)
        val asRead = fingerprintOf(documentId)
        val row = requireNotNull(database.documentsDao().getById(documentId))
        database.documentsDao().replaceThumbnail(documentId, row.thumbnailUri, "dthumb:00000000-0000-4000-8000-000000000099")

        val outcome = commitOneDeletion(
            DocumentDeletionCommit(
                documentId = documentId,
                journalIntentId = INTENT,
                typedArtifacts = listOf(TypedArtifactDeletion(ref, STORAGE_KEY)),
                legacyIntents = emptyList(),
                expectedFingerprint = asRead
            )
        )

        assertEquals(listOf(documentId), outcome.staleDocumentIds)
        assertNotNull(database.documentsDao().getById(documentId))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertEquals(ArtifactState.AVAILABLE.name, database.artifactRegistryDao().getById(PDF_ID)?.state)
    }

    /**
     * The review's probe: startup cleanup selected a draft that was older than its cutoff, and Save
     * committed it before the deletion transaction ran. The coordinator re-plans a changed row from
     * a fresh snapshot, so the fingerprint here is the saved row's, and only an eligibility check
     * inside the transaction can still tell that the row is no longer an expired draft.
     */
    @Test
    fun staleDraftSelectionMustNotDeleteAConcurrentSave() = runBlocking {
        val ref = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val documentId = insertDocument(ref, isPending = true)
        database.documentsDao().markCommitted(documentId)

        val outcome = commitExpiredDraftDeletion(documentId, ref, fingerprintOf(documentId))

        assertEquals(listOf(documentId), outcome.skippedDocumentIds)
        assertSkippedRowKeptEverything(documentId)
    }

    /**
     * Save landed after the snapshot, so the fingerprint is stale too. The precondition must win:
     * reported as stale, the coordinator would plan the saved row's deletion again.
     */
    @Test
    fun aDraftSavedAfterItsSnapshotIsSkippedNotReportedStale() = runBlocking {
        val ref = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val documentId = insertDocument(ref, isPending = true)
        val asSelected = fingerprintOf(documentId)
        database.documentsDao().markCommitted(documentId)

        val outcome = commitExpiredDraftDeletion(documentId, ref, asSelected)

        assertEquals(listOf(documentId), outcome.skippedDocumentIds)
        assertEquals(emptyList<Long>(), outcome.staleDocumentIds)
        assertSkippedRowKeptEverything(documentId)
    }

    @Test
    fun aDraftYoungerThanTheCutoffIsSkipped() = runBlocking {
        val ref = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val documentId = insertDocument(ref, isPending = true)

        val outcome = commitExpiredDraftDeletion(documentId, ref, fingerprintOf(documentId), cutoffMillis = NOW)

        assertEquals(listOf(documentId), outcome.skippedDocumentIds)
        assertSkippedRowKeptEverything(documentId)
    }

    @Test
    fun anExpiredDraftIsDeletedWithItsJournalAndIntents() = runBlocking {
        val ref = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val documentId = insertDocument(ref, isPending = true)

        val outcome = commitExpiredDraftDeletion(documentId, ref, fingerprintOf(documentId))

        assertEquals(emptyList<Long>(), outcome.skippedDocumentIds)
        assertNull(database.documentsDao().getById(documentId))
        assertEquals(1, database.artifactCommitJournalDao().openCount())
        assertEquals(1, database.legacyArtifactDeleteIntentDao().openCount())
        assertEquals(ArtifactState.DELETED.name, database.artifactRegistryDao().getById(PDF_ID)?.state)
    }

    /** The user delete keeps its unconditional semantics: a saved document goes when asked to. */
    @Test
    fun aUserDeleteOfASavedDocumentIsUnconditional() = runBlocking {
        val ref = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val documentId = insertDocument(ref, isPending = false)

        val outcome = commitOneDeletion(
            DocumentDeletionCommit(
                documentId = documentId,
                journalIntentId = INTENT,
                typedArtifacts = listOf(TypedArtifactDeletion(ref, STORAGE_KEY)),
                legacyIntents = emptyList(),
                expectedFingerprint = fingerprintOf(documentId)
            )
        )

        assertEquals(emptyList<Long>(), outcome.skippedDocumentIds)
        assertNull(database.documentsDao().getById(documentId))
    }

    private suspend fun assertSkippedRowKeptEverything(documentId: Long) {
        val row = requireNotNull(database.documentsDao().getById(documentId))
        val ref = ArtifactKind.DOCUMENT_PDF.refOf(ArtifactId(PDF_ID))
        assertEquals("the row still owns its PDF", "${ref.kind.token}:${ref.id.value}", row.fileUri)
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertEquals(0, database.legacyArtifactDeleteIntentDao().openCount())
        assertEquals(ArtifactState.AVAILABLE.name, database.artifactRegistryDao().getById(PDF_ID)?.state)
    }

    private suspend fun commitExpiredDraftDeletion(
        documentId: Long,
        ref: ArtifactRef,
        fingerprint: Any,
        cutoffMillis: Long = NOW + 1
    ) = commitOneDeletion(
        DocumentDeletionCommit(
            documentId = documentId,
            journalIntentId = INTENT,
            typedArtifacts = listOf(TypedArtifactDeletion(ref, STORAGE_KEY)),
            legacyIntents = listOf(
                LegacyArtifactDeleteIntent(LEGACY_INTENT, ArtifactKind.DOCUMENT_THUMBNAIL, null)
            ),
            expectedFingerprint = fingerprint,
            precondition = DocumentDeletionPrecondition.ExpiredDraft(cutoffMillis)
        )
    )

    @Test
    fun typedArtifactIsJournalledAndRetiredWhileTheRowDisappears() = runBlocking {
        val ref = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val documentId = insertDocument(ref)

        val outcome = commitOneDeletion(
            DocumentDeletionCommit(
                documentId = documentId,
                journalIntentId = INTENT,
                typedArtifacts = listOf(TypedArtifactDeletion(ref, STORAGE_KEY)),
                legacyIntents = emptyList(),
                expectedFingerprint = fingerprintOf(documentId)
            )
        )

        assertEquals(1, outcome.typedArtifactsRetired)
        assertEquals(0, outcome.unexpectedTransitions)
        assertNull(database.documentsDao().getById(documentId))
        // DELETED before the row is gone, so the existing journal recovery meets ALREADY_RETIRED
        // instead of retrying a still-live artifact forever.
        assertEquals(
            ArtifactState.DELETED.name,
            database.artifactRegistryDao().getById(PDF_ID)?.state
        )
        assertEquals(1, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun everySourceStateReachesDeleted() = runBlocking {
        listOf(ArtifactState.AVAILABLE, ArtifactState.MISSING, ArtifactState.REGISTERED)
            .forEachIndexed { index, sourceState ->
                val artifactId = "00000000-0000-4000-8000-%012d".format(index + 10)
                val ref = registerArtifact(artifactId, sourceState)
                val documentId = insertDocument(ref)

                val outcome = commitOneDeletion(
                    DocumentDeletionCommit(
                        documentId = documentId,
                        journalIntentId = "$INTENT-$index",
                        typedArtifacts = listOf(TypedArtifactDeletion(ref, STORAGE_KEY)),
                        legacyIntents = emptyList(),
                        expectedFingerprint = fingerprintOf(documentId)
                    )
                )

                assertEquals(0, outcome.unexpectedTransitions)
                assertEquals(
                    "source state $sourceState",
                    ArtifactState.DELETED.name,
                    database.artifactRegistryDao().getById(artifactId)?.state
                )
            }
    }

    @Test
    fun anAlreadyDeletedArtifactIsNotReportedAsUnexpected() = runBlocking {
        val ref = registerArtifact(PDF_ID, ArtifactState.DELETED)
        val documentId = insertDocument(ref)

        val outcome = commitOneDeletion(
            DocumentDeletionCommit(
                documentId = documentId,
                journalIntentId = INTENT,
                typedArtifacts = listOf(TypedArtifactDeletion(ref, STORAGE_KEY)),
                legacyIntents = emptyList(),
                expectedFingerprint = fingerprintOf(documentId)
            )
        )

        // Someone got there first; that is the outcome we wanted, not a fault.
        assertEquals(0, outcome.unexpectedTransitions)
        assertNull(database.documentsDao().getById(documentId))
    }

    @Test
    fun aVanishedRegistryRecordIsReportedButDoesNotBlockTheDeletion() = runBlocking {
        val ref = ArtifactKind.DOCUMENT_PDF.refOf(ArtifactId(PDF_ID))
        val documentId = insertDocument(ref)

        val outcome = commitOneDeletion(
            DocumentDeletionCommit(
                documentId = documentId,
                journalIntentId = INTENT,
                typedArtifacts = listOf(TypedArtifactDeletion(ref, STORAGE_KEY)),
                legacyIntents = emptyList(),
                expectedFingerprint = fingerprintOf(documentId)
            )
        )

        assertEquals(1, outcome.unexpectedTransitions)
        assertNull(database.documentsDao().getById(documentId))
    }

    @Test
    fun legacyIntentSurvivesTheRowItWasWrittenWith() = runBlocking {
        val ref = ArtifactKind.DOCUMENT_PDF.refOf(ArtifactId(PDF_ID))
        val documentId = insertDocument(ref)

        commitOneDeletion(
            DocumentDeletionCommit(
                documentId = documentId,
                journalIntentId = INTENT,
                typedArtifacts = emptyList(),
                legacyIntents = listOf(
                    LegacyArtifactDeleteIntent(
                        intentId = LEGACY_INTENT,
                        kind = ArtifactKind.DOCUMENT_PDF,
                        artifactId = null
                    )
                ),
                expectedFingerprint = fingerprintOf(documentId)
            )
        )

        assertNull(database.documentsDao().getById(documentId))
        val pending = database.legacyArtifactDeleteIntentDao().pending(limit = 8)
        assertEquals(1, pending.size)
        assertEquals(LEGACY_INTENT, pending.first().intentId)
        assertEquals(ArtifactKind.DOCUMENT_PDF.token, pending.first().kind)
        assertNull(pending.first().artifactId)
    }

    @Test
    fun aFailedWriteLeavesTheDocumentAndEveryJournalUntouched() = runBlocking {
        val ref = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val documentId = insertDocument(ref)
        // The same intent twice: the second insert aborts inside the transaction.
        val duplicated = LegacyArtifactDeleteIntent(
            intentId = LEGACY_INTENT,
            kind = ArtifactKind.DOCUMENT_PDF,
            artifactId = null
        )

        runCatching {
            commitOneDeletion(
                DocumentDeletionCommit(
                    documentId = documentId,
                    journalIntentId = INTENT,
                    typedArtifacts = listOf(TypedArtifactDeletion(ref, STORAGE_KEY)),
                    legacyIntents = listOf(duplicated, duplicated),
                    expectedFingerprint = fingerprintOf(documentId)
                )
            )
        }

        assertNotNull(database.documentsDao().getById(documentId))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertEquals(0, database.legacyArtifactDeleteIntentDao().openCount())
        assertEquals(
            ArtifactState.AVAILABLE.name,
            database.artifactRegistryDao().getById(PDF_ID)?.state
        )
    }

    @Test
    fun aBatchRemovesEveryRowInOneTransaction() = runBlocking {
        val first = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val second = registerArtifact(SECOND_PDF_ID, ArtifactState.AVAILABLE)
        val firstId = insertDocument(first)
        val secondId = insertDocument(second)

        val outcome = store.commitDeletion(
            listOf(
                DocumentDeletionCommit(
                    documentId = firstId,
                    journalIntentId = INTENT,
                    typedArtifacts = listOf(TypedArtifactDeletion(first, STORAGE_KEY)),
                    legacyIntents = emptyList(),
                    expectedFingerprint = fingerprintOf(firstId)
                ),
                DocumentDeletionCommit(
                    documentId = secondId,
                    journalIntentId = SECOND_INTENT,
                    typedArtifacts = listOf(TypedArtifactDeletion(second, STORAGE_KEY)),
                    legacyIntents = emptyList(),
                    expectedFingerprint = fingerprintOf(secondId)
                )
            )
        )

        assertEquals(2, outcome.typedArtifactsRetired)
        assertEquals(0, outcome.unexpectedTransitions)
        assertNull(database.documentsDao().getById(firstId))
        assertNull(database.documentsDao().getById(secondId))
        assertEquals(2, database.artifactCommitJournalDao().openCount())
        assertEquals(
            ArtifactState.DELETED.name,
            database.artifactRegistryDao().getById(PDF_ID)?.state
        )
        assertEquals(
            ArtifactState.DELETED.name,
            database.artifactRegistryDao().getById(SECOND_PDF_ID)?.state
        )
    }

    /**
     * The case a multi-select used to get wrong. One deletion per document meant a failure on the
     * second left the first already gone; one transaction means the whole selection survives.
     */
    @Test
    fun aBatchThatFailsOnOneDocumentLeavesEveryOtherRowInPlace() = runBlocking {
        val first = registerArtifact(PDF_ID, ArtifactState.AVAILABLE)
        val second = registerArtifact(SECOND_PDF_ID, ArtifactState.AVAILABLE)
        val firstId = insertDocument(first)
        val secondId = insertDocument(second)
        // The same intent twice, in the second document: the duplicate insert aborts the batch.
        val duplicated = LegacyArtifactDeleteIntent(
            intentId = LEGACY_INTENT,
            kind = ArtifactKind.DOCUMENT_PDF,
            artifactId = null
        )

        runCatching {
            store.commitDeletion(
                listOf(
                    DocumentDeletionCommit(
                        documentId = firstId,
                        journalIntentId = INTENT,
                        typedArtifacts = listOf(TypedArtifactDeletion(first, STORAGE_KEY)),
                        legacyIntents = emptyList(),
                        expectedFingerprint = fingerprintOf(firstId)
                    ),
                    DocumentDeletionCommit(
                        documentId = secondId,
                        journalIntentId = SECOND_INTENT,
                        typedArtifacts = listOf(TypedArtifactDeletion(second, STORAGE_KEY)),
                        legacyIntents = listOf(duplicated, duplicated),
                        expectedFingerprint = fingerprintOf(secondId)
                    )
                )
            )
        }

        assertNotNull(database.documentsDao().getById(firstId))
        assertNotNull(database.documentsDao().getById(secondId))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertEquals(0, database.legacyArtifactDeleteIntentDao().openCount())
        assertEquals(
            ArtifactState.AVAILABLE.name,
            database.artifactRegistryDao().getById(PDF_ID)?.state
        )
        assertEquals(
            ArtifactState.AVAILABLE.name,
            database.artifactRegistryDao().getById(SECOND_PDF_ID)?.state
        )
    }

    private suspend fun registerArtifact(artifactId: String, state: ArtifactState): ArtifactRef {
        val ref = ArtifactKind.DOCUMENT_PDF.refOf(ArtifactId(artifactId))
        database.artifactRegistryDao().insert(
            ArtifactRecord(
                ref = ref,
                state = state,
                storageKey = STORAGE_KEY,
                updatedAtMillis = NOW
            ).toEntity()
        )
        return ref
    }

    private suspend fun insertDocument(ref: ArtifactRef, isPending: Boolean = false): Long =
        database.documentsDao().insert(
            DocumentEntity(
                fileName = "Invoice - A4.pdf",
                fileUri = "${ref.kind.token}:${ref.id.value}",
                thumbnailUri = null,
                createdAt = NOW,
                pageCount = 1,
                isPending = isPending
            )
        )

    private companion object {
        const val INTENT = "delete-intent-1"
        const val SECOND_INTENT = "delete-intent-2"
        const val LEGACY_INTENT = "0123456789abcdef"
        const val PDF_ID = "00000000-0000-4000-8000-000000000001"
        const val SECOND_PDF_ID = "00000000-0000-4000-8000-000000000002"
        const val STORAGE_KEY = "dpdf/00000000-0000-4000-8000-000000000001"
        const val NOW = 5_000L
    }
}
