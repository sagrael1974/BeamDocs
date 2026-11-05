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
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentThumbnailReplacer
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentThumbnailRows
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
 * A thumbnail repair against real Room and a real store, on synthetic files.
 *
 * Since D3 group 2 a legacy path names nothing: the repair puts a ref on a path-shaped column and
 * leaves the readable file in `Thumbnails/` the old path named where it is, with no deletion intent.
 * The D2 drain proved no such column is left on a device. The database and the disk are asked what
 * is left.
 */
@RunWith(AndroidJUnit4::class)
class DocumentThumbnailRepairAndroidTest {

    private lateinit var root: File
    private lateinit var database: AppDatabase
    private lateinit var store: EncryptedSecureDocumentStore
    private lateinit var pdfFiles: PdfFileManager
    private lateinit var committer: DocumentArtifactCommitter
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
        wire()
    }

    private fun wire() {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        val locators = LegacyArtifactLocatorResolver()
        val paths = DocumentArtifactPaths(
            locators = locators,
            storagePaths = ArtifactStoragePathResolver(registry, store)
        )
        val selector = DocumentPdfSelector(
            database.documentsDao(),
            DocumentArtifactRefs(locators),
            paths,
            store,
            dispatchers
        )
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
            rows = RoomDocumentThumbnailRows(dao = database.documentsDao()),
            documentStore = store
        )
        repair = DocumentThumbnailRepair(database.documentsDao(), store, paths, selector, replacer, dispatchers)
    }

    @After
    fun tearDown() {
        database.close()
        root.deleteRecursively()
    }

    @Test
    fun aRepairPutsARefOnTheColumnAndLeavesTheOldPathsFile() = runBlocking {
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
        assertTrue("a legacy path names nothing, so its file stays", plain.exists())
        assertEquals("no deletion intent is opened", 0, legacyIntentRows())
        assertEquals("the repair is done with this row", 0, repair.repairAll())
    }

    @Test
    fun aCancellationBehindTheCommitKeepsTheNewRef() = runBlocking {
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
            assertTrue("a legacy path names nothing, so its file stays", plain.exists())
            assertFalse("the committer took the render", File(source).exists())
            assertEquals(0, legacyIntentRows())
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
        assertEquals(0, legacyIntentRows())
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
        assertEquals(0, legacyIntentRows())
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
    fun aRowWhosePdfIsStillAPathKeepsItsThumbnailAndMintsNothing() = runBlocking {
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
        assertEquals("a row whose PDF is still a path is skipped", plain.absolutePath, row.thumbnailUri)
        assertEquals(pdf.absolutePath, row.fileUri)
        // D3 group 1: nothing mints a pending ref for a legacy PDF column any more.
        assertNull(database.artifactRegistryDao().getByOwner(ArtifactOwnerType.DOCUMENT_PDF.name, id.toString()))
    }

    @Test
    fun aMissingThumbnailIsFilledWithARef() = runBlocking {
        val id = insertDocument(thumbnail = null)

        assertEquals(1, repair.repairAll())

        assertTrue(isRef(database.documentsDao().getById(id)?.thumbnailUri))
    }

    @Test
    fun aThumbnailRefWhoseFileIsGoneIsLeftAlone() = runBlocking {
        val ref = ArtifactRefCodec.encode(ArtifactKind.DOCUMENT_THUMBNAIL.refOf(RandomArtifactIdFactory.newId()))
        val id = insertDocument(thumbnail = ref)

        assertEquals(0, repair.repairAll())

        assertEquals(ref, database.documentsDao().getById(id)?.thumbnailUri)
        assertNull(pdfFiles.thumbnailsDir.listFiles()?.firstOrNull())
    }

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

    /** The schema-33 intent table stays until D3 group 5; nothing may write it any more. */
    private fun legacyIntentRows(): Int =
        database.openHelper.readableDatabase
            .query("SELECT COUNT(*) FROM legacy_artifact_delete_intents")
            .use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }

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
