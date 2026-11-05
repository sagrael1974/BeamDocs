package com.rafaelpaula.beamdocs.documents.data.artifact

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedLegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanTextArtifactSweep
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomLegacyDeletionRecords
import java.io.File
import java.lang.reflect.Proxy
import java.util.UUID
import java.util.concurrent.Executor
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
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
 * The files and the key are synthetic; nothing here touches the app's own storage or Keystore.
 */
@RunWith(AndroidJUnit4::class)
class DocumentDeletionCancellationAndroidTest {

    private lateinit var root: File
    private lateinit var documents: File
    private lateinit var layout: LegacyDeletionStorageLayout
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
        layout = object : LegacyDeletionStorageLayout {
            override fun legacyRoots(): List<File> = listOf(documents)
            override fun payloadDir(): File = File(root, "LegacyDeletionIntents")
            override fun textArtifactDir(): File = File(root, "SecureTextArtifacts")
        }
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
        val policy = LegacyDeletionTargetPolicy(layout)
        val intentStore = EncryptedLegacyDeletionIntentStore(layout, policy, DocumentEnvelopeCipher(StaticKey))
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
                intentDao = database.legacyArtifactDeleteIntentDao(),
                clock = {
                    insideDeletion = true
                    cancelAtClock?.cancel()
                    NOW
                }
            ),
            intentStore = intentStore,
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
            legacyRecovery = LegacyArtifactDeletionRecovery(
                records = RoomLegacyDeletionRecords(
                    intentDao = database.legacyArtifactDeleteIntentDao(),
                    ownerReferenceDao = database.artifactOwnerReferenceDao(),
                    escrowDao = database.artifactEscrowDao(),
                    registry = registry
                ),
                intentStore = intentStore,
                targetPolicy = policy,
                documentStore = files,
                orphanTextSweep = OrphanTextArtifactSweep(
                    store = FileSystemOrphanTextArtifactStore(layout),
                    documentsDao = database.documentsDao(),
                    dispatchers = dispatchers,
                    readers = ArtifactReaderGate()
                ),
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
    fun aCancellationAsTheTransactionEndsStillSweepsTheLegacyFile() = runBlocking {
        val legacyPdf = File(documents, "legacy.pdf").apply { writeText("pdf") }
        val documentId = insertLegacyDocument(legacyPdf)

        val caller = launch(Dispatchers.Default, start = CoroutineStart.LAZY) { coordinator.delete(documentId) }
        cancelAtEnd = caller
        caller.start()
        caller.join()

        assertDeletedAndSwept(caller, documentId, legacyPdf)
    }

    @Test
    fun aCancellationInsideTheTransactionStillCommitsAndSweeps() = runBlocking {
        val legacyPdf = File(documents, "legacy.pdf").apply { writeText("pdf") }
        val documentId = insertLegacyDocument(legacyPdf)

        val caller = launch(Dispatchers.Default, start = CoroutineStart.LAZY) { coordinator.delete(documentId) }
        cancelAtClock = caller
        caller.start()
        caller.join()

        assertDeletedAndSwept(caller, documentId, legacyPdf)
    }

    /** Asserted after the caller finished: the tail had its chance to sweep before the exception. */
    private suspend fun assertDeletedAndSwept(caller: Job, documentId: Long, legacyPdf: File) {
        assertTrue("the cancellation still reaches the caller", caller.isCancelled)
        assertNull("the row is gone", database.documentsDao().getById(documentId))
        assertFalse("the legacy file is swept", legacyPdf.exists())
        assertEquals("no intent is left open", 0, database.legacyArtifactDeleteIntentDao().openCount())
        assertEquals(
            "no payload is left behind",
            emptyList<String>(),
            layout.payloadDir().listFiles().orEmpty().map { it.name }
        )
    }

    private suspend fun insertLegacyDocument(legacyPdf: File): Long =
        database.documentsDao().insert(
            DocumentEntity(
                fileName = "Invoice - A4.pdf",
                fileUri = legacyPdf.absolutePath,
                thumbnailUri = null,
                createdAt = NOW,
                pageCount = 1
            )
        )

    /**
     * Device tests have no Mockito mock maker, so the store is a proxy that does the two things the
     * sweep asks of it on a plain file: whether it exists, and deleting it.
     */
    private fun fileDeletingStore(): SecureDocumentStore =
        Proxy.newProxyInstance(
            SecureDocumentStore::class.java.classLoader,
            arrayOf(SecureDocumentStore::class.java)
        ) { _, method, args ->
            when (method.name) {
                "exists" -> File(args!![0] as String).exists()
                "deleteArtifact" -> {
                    File(args!![0] as String).delete()
                    null
                }
                else -> if (method.returnType == java.lang.Boolean.TYPE) false else null
            }
        } as SecureDocumentStore

    private object StaticKey : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        const val NOW = 5_000L
    }
}
