package com.rafaelpaula.beamdocs.documents.data.local.artifact

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactNaming
import com.rafaelpaula.beamdocs.core.file.TextArtifactStorageLayout
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveOcrResultWrites
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentOcrStateImpl
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrArtifactWrite
import java.io.File
import java.util.UUID
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * SEC2j criterion 6 on real Room, the real encrypted store and real files: the orphan text sweep
 * removes a living document's OCR result files that no column names, and never a file a committed
 * result names. Synthetic text only, in an isolated files directory per test. The sweep's clock runs
 * past the grace window instead of ageing the files.
 */
@RunWith(AndroidJUnit4::class)
class LivingDocumentOrphanTextSweepAndroidTest {

    private lateinit var testRoot: File
    private lateinit var database: AppDatabase
    private lateinit var store: EncryptedSecureDocumentStore
    private lateinit var paths: DocumentArtifactPaths
    private lateinit var textArtifacts: File
    private val liveWrites = LiveOcrResultWrites()
    private val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)

    @Before
    fun setUp() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-text-sweep-${UUID.randomUUID()}").also(File::mkdirs)
        val context = IsolatedStorageContext(appContext, testRoot)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock),
            cipher = DocumentEnvelopeCipher(StaticKey),
            clock = SystemDefaultZoneClock,
            monotonic = TimeSource.Monotonic
        )
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        paths = DocumentArtifactPaths(LegacyArtifactLocatorResolver(), ArtifactStoragePathResolver(registry, store))
        textArtifacts = File(context.filesDir, SecureTextArtifactNaming.DIRECTORY)
    }

    @After
    fun tearDown() {
        database.close()
        testRoot.deleteRecursively()
    }

    /** A process death after the files and before the commit: nothing names them, and they go. */
    @Test
    fun filesWrittenWithoutACommitAreSweptOnALivingDocument() = runBlocking {
        val id = insertDocument()
        // What `updateOcrSuccessWithArtifact` leaves when the process dies before its transaction.
        SecureTextArtifactKind.entries.take(3).forEach { kind ->
            checkNotNull(store.saveTextArtifact(id, kind, "synthetic $kind"))
        }
        assertEquals(3, textFiles().size)

        val young = sweep(now = System.currentTimeMillis()).run()
        assertEquals("younger than the grace window", 0, young.removed)

        val result = sweep().run()

        assertEquals(3, result.removed)
        assertEquals(emptyList<String>(), textFiles())
        assertTrue("the document itself is untouched", database.documentsDao().getById(id) != null)
    }

    @Test
    fun aCommittedResultSurvivesThePassAndReadsBack() = runBlocking {
        val id = insertDocument()
        ocrState(store).updateOcrSuccessWithArtifact(id = id, artifact = write("first layout"), text = "first")

        val result = sweep().run()

        assertEquals(0, result.removed)
        assertEquals(2, textFiles().size)
        assertEquals("first layout", ocrState(store).getReadyOcrLayoutJson(id))
    }

    /** A reprocess whose settle could not delete the previous result: the next pass takes those. */
    @Test
    fun aPreviousResultLeftByAFailedDeleteIsSwept() = runBlocking {
        val id = insertDocument()
        ocrState(store).updateOcrSuccessWithArtifact(id = id, artifact = write("first layout"), text = "first")
        val previous = textFiles().toSet()
        val refusingDelete = object : SecureDocumentStore by store {
            override fun deleteTextArtifact(ref: String?): Boolean = false
        }
        ocrState(refusingDelete).updateOcrSuccessWithArtifact(id = id, artifact = write("second layout"), text = "second")
        assertEquals("the previous files stayed", 4, textFiles().size)
        assertTrue("a reprocess writes suffixed names", (textFiles() - previous).all { it.contains(" (1)") })

        val result = sweep().run()

        assertEquals(2, result.removed)
        assertEquals(textFiles().toSet(), textFiles().toSet() - previous)
        assertEquals(2, textFiles().size)
        assertEquals("second layout", ocrState(store).getReadyOcrLayoutJson(id))
    }

    private suspend fun DocumentOcrStateImpl.updateOcrSuccessWithArtifact(id: Long, artifact: OcrArtifactWrite, text: String) =
        updateOcrSuccessWithArtifact(
            id = id,
            text = text,
            category = null,
            suggestedName = null,
            analysisType = null,
            analysisIssuer = null,
            analysisDate = null,
            analysisConfidence = null,
            artifact = artifact
        )

    private fun write(layout: String) = OcrArtifactWrite(
        status = DocumentOcrArtifactStatus.READY,
        errorCode = null,
        needsReprocess = false,
        lastProcessedAt = 1L,
        sourceKind = "OCR",
        engine = "SYNTHETIC",
        engineVersion = "1",
        artifactVersion = 1,
        layoutVersion = 1,
        readingOrderVersion = 1,
        derivedTextVersion = 1,
        layoutHash = null,
        extractedTextHash = null,
        qualitySummaryJson = null,
        layoutJson = layout,
        extractedTextSnapshot = "$layout snapshot"
    )

    private suspend fun insertDocument(): Long = database.documentsDao().insert(
        DocumentEntity(
            fileName = "Synthetic.pdf",
            fileUri = "dpdf:${UUID.randomUUID()}",
            thumbnailUri = null,
            createdAt = 1L,
            pageCount = 1
        )
    )

    private fun ocrState(documentStore: SecureDocumentStore) = DocumentOcrStateImpl(
        dao = database.documentsDao(),
        artifactDao = database.documentOcrArtifactDao(),
        documentStore = documentStore,
        artifactPaths = paths,
        liveWrites = liveWrites,
        dispatchers = dispatchers,
        clock = SystemDefaultZoneClock,
        privacyLogger = PrivacyLogger()
    )

    private fun sweep(now: Long = System.currentTimeMillis() + 2 * GRACE_WINDOW) = OrphanTextArtifactSweep(
        store = FileSystemOrphanTextArtifactStore(object : TextArtifactStorageLayout {
            override fun textArtifactDir(): File = textArtifacts
        }),
        evidence = RoomOrphanTextArtifactEvidence(database.documentsDao(), database.documentOcrArtifactDao(), paths),
        liveWrites = liveWrites,
        dispatchers = dispatchers,
        clock = { now },
        graceWindowMillis = GRACE_WINDOW,
        readers = ArtifactReaderGate()
    )

    private fun textFiles(): List<String> = textArtifacts.list().orEmpty().sorted()

    private class IsolatedStorageContext(base: Context, private val root: File) : ContextWrapper(base) {
        override fun getFilesDir(): File = File(root, "files").also(File::mkdirs)
        override fun getCacheDir(): File = File(root, "cache").also(File::mkdirs)
    }

    private object StaticKey : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> (index * 7).toByte() }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        val GRACE_WINDOW = OrphanTextArtifactSweep.DEFAULT_GRACE_WINDOW_MILLIS
    }
}
