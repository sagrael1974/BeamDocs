package com.rafaelpaula.beamdocs.documents.data.artifact

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.toEntity
import java.io.File
import java.lang.reflect.Proxy
import java.util.UUID
import java.util.concurrent.Executor
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The cancellation boundary of a deletion, against real Room.
 *
 * Room can commit a transaction and still report the caller's cancellation on the way out; a fake
 * can only imitate that. Here the caller is cancelled from inside the real transaction — through
 * the store's clock, which runs before the first write, and through the query callback at
 * `END TRANSACTION`, after the last one — and the test asks the database and the disk what is left.
 * The artifact is a typed PDF (D3 group 2: a legacy path owns nothing a deletion removes); its file
 * is synthetic, and nothing here touches the app's own storage or Keystore.
 */
@RunWith(AndroidJUnit4::class)
class DocumentDeletionCancellationAndroidTest {

    private lateinit var root: File
    private lateinit var documents: File
    private lateinit var database: AppDatabase
    private lateinit var coordinator: DocumentDeletionCoordinator

    /** The caller to cancel when the deletion transaction reads its clock, before any write. */
    @Volatile private var cancelAtClock: Job? = null
    /** The caller to cancel when the deletion transaction ends, after every write. */
    @Volatile private var cancelAtEnd: Job? = null
    @Volatile private var insideDeletion = false

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        root = File(context.cacheDir, "deletion-cancellation-${UUID.randomUUID()}").apply { mkdirs() }
        documents = File(root, "Documents").apply { mkdirs() }
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .setQueryCallback(
                { sql, _ ->
                    if (insideDeletion && sql.startsWith("END TRANSACTION")) {
                        insideDeletion = false
                        cancelAtEnd?.cancel()
                    }
                },
                Executor { it.run() }
            )
            .build()

        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        val files = fileDeletingStore()
        coordinator = DocumentDeletionCoordinator(
            snapshots = RoomDocumentDeletionSnapshotReader(
                dao = database.documentsDao(),
                artifactDao = database.documentOcrArtifactDao(),
                locators = LegacyArtifactLocatorResolver(),
                registryDao = database.artifactRegistryDao()
            ),
            deletionStore = RoomDocumentDeletionStore(
                database = database,
                documentsDao = database.documentsDao(),
                registry = registry,
                journalDao = database.artifactCommitJournalDao(),
                clock = {
                    insideDeletion = true
                    cancelAtClock?.cancel()
                    NOW
                }
            ),
            journalRecovery = ArtifactCommitJournalRecovery(
                journal = RoomArtifactCommitJournalStore(
                    database = database,
                    journalDao = database.artifactCommitJournalDao(),
                    registryDao = database.artifactRegistryDao(),
                    ownerReferences = database.artifactOwnerReferenceDao()
                ),
                documentStore = files,
                dispatchers = dispatchers
            ),
            documentStore = files,
            newIntentId = { UUID.randomUUID().toString() }
        )
    }

    @After
    fun tearDown() {
        database.close()
        root.deleteRecursively()
    }

    @Test
    fun aCancellationAsTheTransactionEndsStillRemovesTheTypedFile() = runBlocking {
        val pdf = artifactFile()
        val documentId = insertTypedDocument()

        val caller = launch(Dispatchers.Default, start = CoroutineStart.LAZY) { coordinator.delete(documentId) }
        cancelAtEnd = caller
        caller.start()
        caller.join()

        assertDeletedAndRemoved(caller, documentId, pdf)
    }

    @Test
    fun aCancellationInsideTheTransactionStillCommitsAndRemoves() = runBlocking {
        val pdf = artifactFile()
        val documentId = insertTypedDocument()

        val caller = launch(Dispatchers.Default, start = CoroutineStart.LAZY) { coordinator.delete(documentId) }
        cancelAtClock = caller
        caller.start()
        caller.join()

        assertDeletedAndRemoved(caller, documentId, pdf)
    }

    /** D3 group 2: a path names nothing, so the row goes and the files it names stay, with no intent. */
    @Test
    fun aRowWhoseColumnsHoldLegacyPathsGoesAndItsFilesStay() = runBlocking {
        val legacyPdf = File(documents, "legacy.pdf").apply { writeText("pdf") }
        val legacyThumbnail = File(documents, "legacy.jpg").apply { writeText("jpg") }
        val documentId = database.documentsDao().insert(
            DocumentEntity(
                fileName = "Invoice - A4.pdf",
                fileUri = legacyPdf.absolutePath,
                thumbnailUri = legacyThumbnail.absolutePath,
                createdAt = NOW,
                pageCount = 1
            )
        )

        coordinator.delete(documentId)

        assertNull("the row is gone", database.documentsDao().getById(documentId))
        assertTrue("the PDF file stays", legacyPdf.exists())
        assertTrue("the thumbnail file stays", legacyThumbnail.exists())
        assertEquals("nothing was journalled", 0, database.artifactCommitJournalDao().openCount())
        assertEquals("no deletion intent was opened", 0, legacyIntentRows())
    }

    /**
     * Asserted after the caller finished: the tail had its chance to remove the file before the
     * exception. A skipped tail leaves the file and an open journal row for the background pass.
     */
    private suspend fun assertDeletedAndRemoved(caller: Job, documentId: Long, pdf: File) {
        assertTrue("the cancellation still reaches the caller", caller.isCancelled)
        assertNull("the row is gone", database.documentsDao().getById(documentId))
        assertEquals(ArtifactState.DELETED.name, database.artifactRegistryDao().getById(PDF_ID)?.state)
        assertFalse("the tail removed the file", pdf.exists())
        assertEquals("the tail closed the journal row", 0, database.artifactCommitJournalDao().openCount())
    }

    private fun artifactFile(): File = File(documents, "typed.bdpdf").apply { writeText("pdf") }

    /** The schema-33 intent table stays until D3 group 5; nothing may write it any more. */
    private fun legacyIntentRows(): Int =
        database.openHelper.readableDatabase
            .query("SELECT COUNT(*) FROM legacy_artifact_delete_intents")
            .use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }

    private suspend fun insertTypedDocument(): Long {
        val ref = ArtifactKind.DOCUMENT_PDF.refOf(ArtifactId(PDF_ID))
        database.artifactRegistryDao().insert(
            ArtifactRecord(
                ref = ref,
                state = ArtifactState.AVAILABLE,
                storageKey = STORAGE_KEY,
                updatedAtMillis = NOW
            ).toEntity()
        )
        return database.documentsDao().insert(
            DocumentEntity(
                fileName = "Invoice - A4.pdf",
                fileUri = ArtifactRefCodec.encode(ref),
                thumbnailUri = null,
                createdAt = NOW,
                pageCount = 1
            )
        )
    }

    /**
     * Device tests have no Mockito mock maker, so the store is a proxy that does the three things the
     * tail asks of it on a plain file: where a storage key lives, whether it exists, and deleting it.
     */
    private fun fileDeletingStore(): SecureDocumentStore =
        Proxy.newProxyInstance(
            SecureDocumentStore::class.java.classLoader,
            arrayOf(SecureDocumentStore::class.java)
        ) { _, method, args ->
            when (method.name) {
                "artifactPath" -> File(documents, "typed.bdpdf").absolutePath
                "exists" -> File(args!![0] as String).exists()
                "deleteArtifact" -> {
                    File(args!![0] as String).delete()
                    null
                }
                else -> if (method.returnType == java.lang.Boolean.TYPE) false else null
            }
        } as SecureDocumentStore

    private companion object {
        const val NOW = 5_000L
        const val PDF_ID = "00000000-0000-4000-8000-000000000001"
        const val STORAGE_KEY = "dpdf/00000000-0000-4000-8000-000000000001"
    }
}
