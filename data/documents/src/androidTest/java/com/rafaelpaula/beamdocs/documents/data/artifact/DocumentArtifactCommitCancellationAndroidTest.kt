package com.rafaelpaula.beamdocs.documents.data.artifact

import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import java.io.File
import java.util.UUID
import java.util.concurrent.Executor
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The cancellation boundary of a new document's commit, against real Room.
 *
 * Room can commit a transaction and still report the caller's cancellation on the way out, because
 * its transaction coroutine is a child of the caller's and can finish after the row was handed over;
 * a fake can only imitate that. Here the caller is cancelled through the query callback at the
 * committing transaction's `END TRANSACTION`, after the row and the journal close were written, and
 * the test asks the database and the disk what is left. The key is synthetic, so nothing here
 * touches the Keystore.
 */
@RunWith(AndroidJUnit4::class)
class DocumentArtifactCommitCancellationAndroidTest {

    private lateinit var database: AppDatabase
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private lateinit var registry: RoomArtifactRegistry
    private lateinit var committer: DocumentArtifactCommitter

    /** The caller to cancel when the committing transaction ends, after every write. */
    @Volatile private var cancelAtEnd: Job? = null
    @Volatile private var insideCommit = false

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .setQueryCallback(
                { sql, _ ->
                    if (insideCommit && sql.startsWith("END TRANSACTION")) {
                        insideCommit = false
                        cancelAtEnd?.cancel()
                    }
                },
                Executor { it.run() }
            )
            .build()
        pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock)
        documentStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(StaticKey),
            monotonic = TimeSource.Monotonic,
            clock = SystemDefaultZoneClock
        )
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val liveIntents = LiveCommitIntents()
        committer = DocumentArtifactCommitter(
            liveIntents = liveIntents,
            store = RoomArtifactCommitStore(
                database = database,
                registryDao = database.artifactRegistryDao(),
                journalDao = database.artifactCommitJournalDao(),
                idFactory = RandomArtifactIdFactory,
                clock = System::currentTimeMillis
            ),
            recovery = ArtifactCommitJournalRecovery(
                liveIntents = liveIntents,
                journal = RoomArtifactCommitJournalStore(
                    database = database,
                    journalDao = database.artifactCommitJournalDao(),
                    registryDao = database.artifactRegistryDao(),
                    ownerReferences = database.artifactOwnerReferenceDao()
                ),
                documentStore = documentStore,
                dispatchers = dispatchers,
                clock = System::currentTimeMillis,
                graceWindowMillis = 0L
            ),
            documentStore = documentStore,
            dispatchers = dispatchers
        )
    }

    @After
    fun tearDown() {
        database.close()
        pdfFileManager.documentsDir.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun aCancellationAsTheCommitEndsKeepsTheDocumentAndDropsThePlaintextSource() = runBlocking {
        val source = File(pdfFileManager.documentsDir, "cancelled-${UUID.randomUUID()}.pdf")
        writeOnePagePdf(source)
        var pdfRef: String? = null

        val caller = launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
            committer.commit(source.absolutePath, thumbnailSourcePath = null) { ref, _ ->
                pdfRef = ref
                insideCommit = true
                insertDocument(ref)
            }
        }
        cancelAtEnd = caller
        caller.start()
        caller.join()

        assertTrue("the cancellation still reaches the caller", caller.isCancelled)
        val committedRef = requireNotNull(pdfRef)
        assertEquals(listOf(committedRef), database.documentsDao().getAllSnapshot().map { it.fileUri })
        val record = requireNotNull(
            registry.recordOf(requireNotNull(ArtifactRefCodec.decodeOrNull(committedRef, ArtifactKind.DOCUMENT_PDF)))
        )
        assertEquals("the row's ref is never taken back", ArtifactState.REGISTERED.name, record.state.name)
        assertTrue(
            "the row's copy stays on disk",
            File(requireNotNull(documentStore.artifactPath(requireNotNull(record.storageKey), ArtifactKind.DOCUMENT_PDF)))
                .isFile
        )
        assertFalse("the plaintext source is a duplicate once the row owns it", source.exists())
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aCancellationWithADeclinedRowStillTakesTheCopyBack() = runBlocking {
        val source = File(pdfFileManager.documentsDir, "declined-${UUID.randomUUID()}.pdf")
        writeOnePagePdf(source)

        val caller = launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
            committer.commit<Long>(source.absolutePath, thumbnailSourcePath = null) { _, _ ->
                insideCommit = true
                null
            }
        }
        cancelAtEnd = caller
        caller.start()
        caller.join()

        assertTrue("the cancellation still reaches the caller", caller.isCancelled)
        assertEquals(emptyList<DocumentEntity>(), database.documentsDao().getAllSnapshot())
        assertFalse(
            "no ref this commit minted may stay live",
            database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name)
        )
        val retired = database.artifactRegistryDao()
            .inState(ArtifactState.DELETED.name, ArtifactKind.DOCUMENT_PDF.token, limit = 8)
            .single()
        assertFalse(
            "the reserved copy goes back with its ref",
            File(requireNotNull(documentStore.artifactPath(requireNotNull(retired.storageKey), ArtifactKind.DOCUMENT_PDF)))
                .exists()
        )
        assertTrue("the source stays the caller's", source.exists())
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    private suspend fun insertDocument(pdfRef: String): Long =
        database.documentsDao().insert(
            DocumentEntity(
                fileName = "Invoice - A4.pdf",
                fileUri = pdfRef,
                thumbnailUri = null,
                createdAt = NOW,
                pageCount = 1
            )
        )

    private fun writeOnePagePdf(target: File) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
    }

    private object StaticKey : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        const val NOW = 5_000L
    }
}
