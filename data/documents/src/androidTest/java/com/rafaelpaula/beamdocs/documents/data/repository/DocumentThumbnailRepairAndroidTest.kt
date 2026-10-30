package com.rafaelpaula.beamdocs.documents.data.repository

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.AndroidLegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedLegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentThumbnailReplacer
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentThumbnailRows
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomLegacyDeletionRecords
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import java.io.File
import java.util.UUID
import java.util.concurrent.Executor
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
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
 * A thumbnail repair against real Room, a real store and real recovery, on synthetic files.
 *
 * The readable file in `Thumbnails/` is the point: a process death behind the commit must not leave
 * a document image nothing names. A held reader gate stands in for that death, because it stops the
 * tail exactly where the process would have stopped, and recovery then runs as it would on the next
 * start. The database and the disk are asked what is left.
 */
@RunWith(AndroidJUnit4::class)
class DocumentThumbnailRepairAndroidTest {

    private lateinit var root: File
    private lateinit var database: AppDatabase
    private lateinit var store: EncryptedSecureDocumentStore
    private lateinit var pdfFiles: PdfFileManager
    private lateinit var layout: LegacyDeletionStorageLayout
    private lateinit var committer: DocumentArtifactCommitter
    private lateinit var recovery: LegacyArtifactDeletionRecovery
    private lateinit var replacer: DocumentThumbnailReplacer
    private lateinit var repair: DocumentThumbnailRepair
    private val readers = ArtifactReaderGate()

    @Volatile private var cancelAtEnd: Job? = null
    @Volatile private var insideReplace = false

    @Before
    fun setUp() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        root = File(appContext.filesDir, "qa-thumbnail-repair-${UUID.randomUUID()}").also(File::mkdirs)
        val context = IsolatedStorageContext(appContext, root)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .setQueryCallback(
                { sql, _ ->
                    if (sql.startsWith("UPDATE documents SET thumbnailUri")) insideReplace = true
                    if (insideReplace && sql.startsWith("END TRANSACTION")) {
                        insideReplace = false
                        cancelAtEnd?.cancel()
                    }
                },
                Executor { it.run() }
            )
            .build()
        pdfFiles = PdfFileManager(context)
        val cipher = DocumentEnvelopeCipher(StaticKey)
        store = EncryptedSecureDocumentStore(context = context, pdfFileManager = pdfFiles, cipher = cipher)
        layout = AndroidLegacyDeletionStorageLayout(context)
        wire(cipher)
    }

    private fun wire(cipher: DocumentEnvelopeCipher) {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        val locators = LegacyArtifactLocatorResolver(registry)
        val materialization = object : ArtifactMaterializationScheduler {
            override fun enqueue() = Unit
        }
        val paths = DocumentArtifactPaths(
            locators = locators,
            readPaths = ArtifactReadPathResolver(
                locators = locators,
                materializedPaths = ArtifactStoragePathResolver(registry, store),
                materialization = materialization
            )
        )
        val selector = DocumentPdfSelector(
            database.documentsDao(),
            DocumentArtifactRefs(locators, registry),
            paths,
            store,
            dispatchers
        )
        val policy = LegacyDeletionTargetPolicy(layout)
        val intents = EncryptedLegacyDeletionIntentStore(layout, policy, cipher)
        val journalRecovery = ArtifactCommitJournalRecovery(
            journal = RoomArtifactCommitJournalStore(
                database = database,
                journalDao = database.artifactCommitJournalDao(),
                registryDao = database.artifactRegistryDao(),
                ownerReferences = database.artifactOwnerReferenceDao()
            ),
            documentStore = store,
            dispatchers = dispatchers,
            clock = System::currentTimeMillis,
            graceWindowMillis = 0L,
            readers = readers
        )
        recovery = LegacyArtifactDeletionRecovery(
            records = RoomLegacyDeletionRecords(
                intentDao = database.legacyArtifactDeleteIntentDao(),
                documentsDao = database.documentsDao(),
                ownerReferenceDao = database.artifactOwnerReferenceDao(),
                escrowDao = database.artifactEscrowDao(),
                registry = registry
            ),
            intentStore = intents,
            targetPolicy = policy,
            documentStore = store,
            orphanTextArtifacts = FileSystemOrphanTextArtifactStore(layout),
            dispatchers = dispatchers,
            readers = readers
        )
        committer = DocumentArtifactCommitter(
            store = RoomArtifactCommitStore(
                database = database,
                registryDao = database.artifactRegistryDao(),
                journalDao = database.artifactCommitJournalDao(),
                idFactory = RandomArtifactIdFactory,
                clock = System::currentTimeMillis
            ),
            recovery = journalRecovery,
            documentStore = store,
            dispatchers = dispatchers
        )
        replacer = DocumentThumbnailReplacer(
            artifacts = committer,
            rows = RoomDocumentThumbnailRows(
                dao = database.documentsDao(),
                artifacts = RoomDocumentDeletionSnapshotReader(
                    dao = database.documentsDao(),
                    artifactDao = database.documentOcrArtifactDao(),
                    locators = locators,
                    registryDao = database.artifactRegistryDao()
                ),
                registry = registry,
                journalDao = database.artifactCommitJournalDao(),
                intentDao = database.legacyArtifactDeleteIntentDao()
            ),
            documentStore = store,
            intentStore = intents,
            journalRecovery = journalRecovery,
            legacyRecovery = recovery,
            readers = readers,
            materialization = materialization
        )
        repair = DocumentThumbnailRepair(database.documentsDao(), store, paths, selector, replacer, dispatchers)
    }

    @After
    fun tearDown() {
        database.close()
        root.deleteRecursively()
    }

    @Test
    fun aRepairMovesAReadableThumbnailOntoARefAndRemovesTheFile() = runBlocking {
        val plain = readableThumbnail()
        val id = insertDocument(thumbnail = plain.absolutePath)

        assertEquals(1, repair.repairAll())

        val row = requireNotNull(database.documentsDao().getById(id))
        val ref = requireNotNull(ArtifactRefCodec.decodeOrNull(row.thumbnailUri, ArtifactKind.DOCUMENT_THUMBNAIL))
        val record = requireNotNull(database.artifactRegistryDao().getById(ref.id.value))
        assertEquals(ArtifactState.REGISTERED.name, record.state)
        val stored = File(requireNotNull(store.artifactPath(requireNotNull(record.storageKey), ArtifactKind.DOCUMENT_THUMBNAIL)))
        assertTrue("the thumbnail now lives under its storage key", stored.exists())
        assertFalse("the bytes must not stay readable", stored.readBytes().contentEquals(READABLE_IMAGE))
        assertFalse(plain.exists())
        assertEquals(0, openIntents())
        assertEquals(0, payloads())
        assertEquals("the repair is done with this row", 0, repair.repairAll())
    }

    @Test
    fun recoveryRemovesAReadableThumbnailLeftBehindByAProcessDeath() = runBlocking {
        val plain = readableThumbnail()
        val id = insertDocument(thumbnail = plain.absolutePath)

        val replaced = behindAHeldTail { replacer.replace(requireNotNull(database.documentsDao().getById(id)), rendered()) }

        assertTrue(replaced)
        assertTrue("the commit landed, the tail did not run", plain.exists())
        assertEquals(1, openIntents())

        val report = recovery.runPending()

        assertEquals(1, report.deleted)
        assertFalse("nothing names this image any more, so it must go", plain.exists())
        assertEquals(0, openIntents())
        assertEquals(0, payloads())
    }

    @Test
    fun recoveryKeepsAThumbnailASecondDocumentNamesThroughAnAliasUntilItsLastOwnerLeaves() = runBlocking {
        val plain = readableThumbnail()
        val first = insertDocument(thumbnail = plain.absolutePath)
        val second = insertDocument(thumbnail = "file://${plain.absolutePath}")

        behindAHeldTail { replacer.replace(requireNotNull(database.documentsDao().getById(first)), rendered()) }
        val shared = recovery.runPending()

        assertEquals(1, shared.shared)
        assertTrue("the second document still shows this file", plain.exists())
        assertEquals("file://${plain.absolutePath}", database.documentsDao().getById(second)?.thumbnailUri)
        assertEquals(0, openIntents())

        behindAHeldTail { replacer.replace(requireNotNull(database.documentsDao().getById(second)), rendered()) }
        val last = recovery.runPending()

        assertEquals(1, last.deleted)
        assertFalse(plain.exists())
        assertEquals(0, openIntents())
    }

    @Test
    fun aCancellationBehindTheCommitStillRemovesTheOldFile() = runBlocking {
        repeat(RUNS) {
            val plain = readableThumbnail()
            val id = insertDocument(thumbnail = plain.absolutePath)
            val source = rendered()
            val row = requireNotNull(database.documentsDao().getById(id))

            val caller = coroutineScope {
                launch(Dispatchers.Default, start = CoroutineStart.LAZY) { replacer.replace(row, source) }.also { job ->
                    cancelAtEnd = job
                    job.start()
                    job.join()
                    cancelAtEnd = null
                }
            }

            assertTrue(caller.isCancelled)
            assertTrue(isRef(database.documentsDao().getById(id)?.thumbnailUri))
            assertFalse("a discarded payload would strand this file", plain.exists())
            assertFalse(File(source).exists())
            assertEquals(0, openIntents())
            assertEquals(0, payloads())
        }
    }

    @Test
    fun aLostCompareAndSetKeepsTheColumnAndLeavesNothingBehind() = runBlocking {
        val plain = readableThumbnail()
        val id = insertDocument(thumbnail = plain.absolutePath)
        val stale = requireNotNull(database.documentsDao().getById(id))
        val newer = ArtifactRefCodec.encode(ArtifactKind.DOCUMENT_THUMBNAIL.refOf(RandomArtifactIdFactory.newId()))
        database.documentsDao().replaceThumbnail(id, plain.absolutePath, newer)
        val source = rendered()

        assertFalse(replacer.replace(stale, source))

        assertEquals(newer, database.documentsDao().getById(id)?.thumbnailUri)
        assertFalse("the render is released", File(source).exists())
        assertTrue("nobody asked to delete the old file", plain.exists())
        assertEquals(0, openIntents())
        assertEquals(0, payloads())
        assertEquals("the reserved ref is retired", 0, thumbnailRecordsIn(ArtifactState.REGISTERED))
    }

    @Test
    fun aFailedCopyKeepsTheColumnAndLeavesNothingBehind() = runBlocking {
        val plain = readableThumbnail()
        val id = insertDocument(thumbnail = plain.absolutePath)
        val row = requireNotNull(database.documentsDao().getById(id))
        val missingSource = File(root, "never-rendered.bdthumb").absolutePath

        assertFalse(replacer.replace(row, missingSource))

        assertEquals(plain.absolutePath, database.documentsDao().getById(id)?.thumbnailUri)
        assertTrue(plain.exists())
        assertEquals(0, openIntents())
        assertEquals(0, payloads())
        assertEquals(0, thumbnailRecordsIn(ArtifactState.REGISTERED))
    }

    @Test
    fun aRenameThatLandedDuringTheRenderStays() = runBlocking {
        val plain = readableThumbnail()
        val id = insertDocument(thumbnail = plain.absolutePath)
        val stale = requireNotNull(database.documentsDao().getById(id))
        database.documentsDao().updateFileName(id, "Renamed.pdf", DocumentNameSource.USER)

        assertTrue(replacer.replace(stale, rendered()))

        val row = requireNotNull(database.documentsDao().getById(id))
        assertEquals("Renamed.pdf", row.fileName)
        assertTrue(isRef(row.thumbnailUri))
    }

    @Test
    fun aRowWhosePdfIsStillAPathKeepsItsThumbnailAndGetsItsPdfRefMinted() = runBlocking {
        val plain = readableThumbnail()
        val pdf = File(pdfFiles.documentsDir, "legacy-${UUID.randomUUID()}.pdf").also(::writeOnePagePdf)
        val id = database.documentsDao().insert(
            DocumentEntity(
                fileName = "Synthetic.pdf",
                fileUri = pdf.absolutePath,
                thumbnailUri = plain.absolutePath,
                createdAt = NOW,
                pageCount = 1
            )
        )

        assertEquals(0, repair.repairAll())

        val row = requireNotNull(database.documentsDao().getById(id))
        assertEquals("the storage migration still owns this row", plain.absolutePath, row.thumbnailUri)
        assertEquals(pdf.absolutePath, row.fileUri)
        val pending = database.artifactRegistryDao().getByOwner(ArtifactOwnerType.DOCUMENT_PDF.name, id.toString())
        assertEquals(ArtifactState.MIGRATION_PENDING.name, pending?.state)
        assertEquals(0, openIntents())
    }

    @Test
    fun aMissingThumbnailIsFilledWithARef() = runBlocking {
        val id = insertDocument(thumbnail = null)

        assertEquals(1, repair.repairAll())

        assertTrue(isRef(database.documentsDao().getById(id)?.thumbnailUri))
        assertEquals(0, openIntents())
    }

    @Test
    fun aThumbnailRefWhoseFileIsGoneIsLeftAlone() = runBlocking {
        val ref = ArtifactRefCodec.encode(ArtifactKind.DOCUMENT_THUMBNAIL.refOf(RandomArtifactIdFactory.newId()))
        val id = insertDocument(thumbnail = ref)

        assertEquals(0, repair.repairAll())

        assertEquals(ref, database.documentsDao().getById(id)?.thumbnailUri)
        assertNull(pdfFiles.thumbnailsDir.listFiles()?.firstOrNull())
    }

    /** Runs [block] while a reader holds the gate: its tail defers, as if the process had died there. */
    private suspend fun <T> behindAHeldTail(block: suspend () -> T): T = readers.reading { block() }

    /** A committed document the production way: its PDF is a ref, its thumbnail column is [thumbnail]. */
    private suspend fun insertDocument(thumbnail: String?): Long {
        val source = File(pdfFiles.documentsDir, "source-${UUID.randomUUID()}.pdf").also(::writeOnePagePdf)
        val committed = committer.commit(source.absolutePath, null) { pdfRef, _ ->
            database.documentsDao().insert(
                DocumentEntity(
                    fileName = "Synthetic.pdf",
                    fileUri = pdfRef,
                    thumbnailUri = thumbnail,
                    createdAt = NOW,
                    pageCount = 1
                )
            )
        }
        return (committed as DocumentCommitResult.Committed).value
    }

    private fun readableThumbnail(): File =
        File(pdfFiles.thumbnailsDir, "plain-${UUID.randomUUID()}.jpg").apply { writeBytes(READABLE_IMAGE) }

    private fun rendered(): String =
        File(root, "rendered-${UUID.randomUUID()}.jpg").apply { writeBytes(READABLE_IMAGE) }.absolutePath

    private fun isRef(value: String?): Boolean =
        ArtifactRefCodec.decodeOrNull(value, ArtifactKind.DOCUMENT_THUMBNAIL) != null

    private suspend fun openIntents(): Int = database.legacyArtifactDeleteIntentDao().openCount()

    private fun payloads(): Int = layout.payloadDir().listFiles()?.size ?: 0

    private suspend fun thumbnailRecordsIn(state: ArtifactState): Int =
        database.artifactRegistryDao().inState(state.name, ArtifactKind.DOCUMENT_THUMBNAIL.token, limit = 100).size

    private fun writeOnePagePdf(target: File) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
    }

    private class IsolatedStorageContext(base: Context, private val root: File) : ContextWrapper(base) {
        override fun getFilesDir(): File = File(root, "files").also(File::mkdirs)
        override fun getCacheDir(): File = File(root, "cache").also(File::mkdirs)
    }

    private object StaticKey : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        const val RUNS = 20
        const val NOW = 7_000L
        val READABLE_IMAGE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
    }
}
