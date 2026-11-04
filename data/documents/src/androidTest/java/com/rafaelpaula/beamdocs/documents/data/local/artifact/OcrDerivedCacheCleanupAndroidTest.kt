package com.rafaelpaula.beamdocs.documents.data.local.artifact

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.AndroidLegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.FileSystemRetiredOcrCacheArtifactStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactNaming
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import java.io.File
import java.util.UUID
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * D1b against real Room and real encrypted files: the derived-cache retirement drains its files and
 * rows, keeps every canonical OCR file of a living document readable, and stays consistent with a
 * document deletion on either side of it.
 */
@RunWith(AndroidJUnit4::class)
class OcrDerivedCacheCleanupAndroidTest {

    private lateinit var testRoot: File
    private lateinit var database: AppDatabase
    private lateinit var store: EncryptedSecureDocumentStore
    private lateinit var textArtifacts: File
    private lateinit var files: FileSystemRetiredOcrCacheArtifactStore

    @Before
    fun setUp() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-derived-cache-${UUID.randomUUID()}").also(File::mkdirs)
        val context = IsolatedStorageContext(appContext, testRoot)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = PdfFileManager(context),
            cipher = DocumentEnvelopeCipher(StaticKey)
        )
        val layout = AndroidLegacyDeletionStorageLayout(context)
        textArtifacts = layout.textArtifactDir()
        files = FileSystemRetiredOcrCacheArtifactStore(layout)
    }

    @After
    fun tearDown() {
        database.close()
        testRoot.deleteRecursively()
    }

    @Test
    fun repeatedPassesDrainTheCacheAndKeepTheCanonicalOcrReadable() = runBlocking {
        val canonical = (1..3).associate { run ->
            val id = insertDocument(run)
            givenACachedResult(id, run)
            id to canonicalFiles(id, run)
        }
        // A derived file of a document that no longer exists, named by no row.
        store.saveTextArtifact(ORPHAN_ID, SecureTextArtifactKind.OCR_DERIVED_SEGMENTS, "orphan")

        val results = mutableListOf<OcrDerivedCacheCleanupResult>()
        do {
            results += cleanup(RoomOcrDerivedCacheRows(database.documentsDao())).runBatch(limit = 2)
        } while (results.last().needsRetry && results.size < MAX_PASSES)

        assertEquals("a pass deletes one batch of rows, not the table", 2, results.first().rowsDeleted)
        assertEquals("a pass tries one batch of files", 2, results.first().filesRemoved)
        assertTrue("the drain ended on its own", results.size < MAX_PASSES)
        assertEquals("no derived file is left", emptyList<String>(), derivedFileNames())
        assertEquals("no cache row is left", 0, cacheRowCount())
        assertEquals("every document is still there", 3, documentCount())
        canonical.values.flatten().forEach { (path, text) ->
            assertEquals("a canonical OCR file still reads back", text, store.readTextArtifact(path))
        }
    }

    @Test
    fun aDeletionThatReadTheCacheRowBeforeThePassStillCompletes() = runBlocking {
        val id = insertDocument(1)
        givenACachedResult(id, 1)
        val snapshot = checkNotNull(snapshotReader().snapshot(id))
        assertEquals("the snapshot names both cache files", 2, snapshot.ocrTextValues.size)

        cleanup(RoomOcrDerivedCacheRows(database.documentsDao())).runBatch(limit = 10)
        // The deletion's tail, on files the pass already removed.
        snapshot.ocrTextValues.forEach(store::deleteTextArtifact)
        database.documentsDao().deleteByIds(listOf(id))

        assertEquals(0, documentCount())
        assertEquals(emptyList<String>(), derivedFileNames())
        assertEquals(0, cacheRowCount())
    }

    @Test
    fun aDeletionBeforeThePassLeavesItsCacheFilesToThePass() = runBlocking {
        val id = insertDocument(1)
        givenACachedResult(id, 1)
        // The row and its cascaded cache row go; a process death takes the tail with it.
        database.documentsDao().deleteByIds(listOf(id))
        assertEquals(0, cacheRowCount())
        assertTrue(derivedFileNames().isNotEmpty())

        cleanup(RoomOcrDerivedCacheRows(database.documentsDao())).runBatch(limit = 10)

        assertEquals(emptyList<String>(), derivedFileNames())
    }

    @Test
    fun aPassStoppedBetweenFilesAndRowsIsFinishedByTheNext() = runBlocking {
        (1..2).forEach { run -> givenACachedResult(insertDocument(run), run) }
        val dying = object : OcrDerivedCacheRows {
            override suspend fun deleteBatch(limit: Int): Int = throw CancellationException("process_gone")
        }

        // The cancellation ends only this child; the scope itself completes.
        coroutineScope {
            launch(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
                cleanup(dying).runBatch(limit = 10)
            }
        }
        assertEquals("the files went before the stop", emptyList<String>(), derivedFileNames())
        assertEquals("the rows are still there", 2, cacheRowCount())

        val result = cleanup(RoomOcrDerivedCacheRows(database.documentsDao())).runBatch(limit = 10)

        assertEquals(2, result.rowsDeleted)
        assertEquals(0, cacheRowCount())
    }

    private fun cleanup(rows: OcrDerivedCacheRows) = OcrDerivedCacheCleanup(
        rows = rows,
        files = files,
        dispatchers = dispatchers,
        random = Random(SEED)
    )

    private fun snapshotReader(): RoomDocumentDeletionSnapshotReader {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        return RoomDocumentDeletionSnapshotReader(
            dao = database.documentsDao(),
            artifactDao = database.documentOcrArtifactDao(),
            locators = LegacyArtifactLocatorResolver(registry),
            registryDao = database.artifactRegistryDao()
        )
    }

    /** A cache row as the retired write left it, two named files, plus a smart summary and a suffixed copy. */
    private fun givenACachedResult(id: Long, run: Int) {
        val entities = checkNotNull(store.saveTextArtifact(id, SecureTextArtifactKind.OCR_DERIVED_ENTITIES, "e$run"))
        val segments = checkNotNull(store.saveTextArtifact(id, SecureTextArtifactKind.OCR_DERIVED_SEGMENTS, "s$run"))
        store.saveTextArtifact(id, SecureTextArtifactKind.OCR_DERIVED_SMART_SUMMARY, "m$run")
        store.saveTextArtifact(id, SecureTextArtifactKind.OCR_DERIVED_ENTITIES, "e$run again")
        database.openHelper.writableDatabase.execSQL(
            "INSERT INTO document_ocr_derived_caches (documentId, sourceLayoutHash, entityExtractorVersion, " +
                "segmenterVersion, intelligenceVersion, entitiesJson, segmentsJson, createdAt, updatedAt) " +
                "VALUES (?, ?, 1, 1, 0, ?, ?, ?, ?)",
            arrayOf<Any>(id, "layout-$run", entities, segments, NOW, NOW)
        )
    }

    private fun canonicalFiles(id: Long, run: Int): List<Pair<String, String>> = listOf(
        SecureTextArtifactKind.OCR_LAYOUT,
        SecureTextArtifactKind.OCR_TEXT_SNAPSHOT,
        SecureTextArtifactKind.OCR_QUALITY_SUMMARY
    ).map { kind ->
        val text = "${kind.name} $run"
        checkNotNull(store.saveTextArtifact(id, kind, text)) to text
    }

    private fun derivedFileNames(): List<String> =
        textArtifacts.listFiles().orEmpty().map(File::getName).filter(SecureTextArtifactNaming::isOcrDerivedCache)

    private fun cacheRowCount(): Int = count("SELECT COUNT(*) FROM document_ocr_derived_caches")

    private fun documentCount(): Int = count("SELECT COUNT(*) FROM documents")

    private fun count(sql: String): Int =
        database.openHelper.readableDatabase.query(sql).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private suspend fun insertDocument(run: Int): Long = database.documentsDao().insert(
        DocumentEntity(
            fileName = "Synthetic $run.pdf",
            fileUri = "/legacy/plain-$run.pdf",
            thumbnailUri = null,
            createdAt = NOW,
            pageCount = 1
        )
    )

    private class IsolatedStorageContext(base: Context, private val root: File) : ContextWrapper(base) {
        override fun getFilesDir(): File = File(root, "files").also(File::mkdirs)
        override fun getCacheDir(): File = File(root, "cache").also(File::mkdirs)
    }

    private object StaticKey : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        const val NOW = 7_000L
        const val ORPHAN_ID = 999L
        const val SEED = 1
        const val MAX_PASSES = 20
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
    }
}
