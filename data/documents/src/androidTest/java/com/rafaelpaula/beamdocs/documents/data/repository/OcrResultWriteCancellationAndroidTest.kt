package com.rafaelpaula.beamdocs.documents.data.repository

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrDerivedCacheWrite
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the OCR result write sees when its worker is cancelled as the write ends (C0.9).
 *
 * [DocumentsRepositoryImpl.updateOcrSuccessWithArtifact] writes the new OCR text files first and
 * then the row in one `@Transaction`. Here the caller is cancelled through the query callback at
 * the `END TRANSACTION` that closes that write, against real Room and real encrypted files. The DAO
 * test measures the mechanism; the repository test states what must hold for the files.
 */
@RunWith(AndroidJUnit4::class)
class OcrResultWriteCancellationAndroidTest {

    private lateinit var testRoot: File
    private lateinit var database: AppDatabase
    private lateinit var repository: DocumentsRepositoryImpl

    @Volatile private var cancelAtEnd: Job? = null
    @Volatile private var insideOcrWrite = false

    @Before
    fun setUp() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-ocr-write-${UUID.randomUUID()}").also(File::mkdirs)
        val context = IsolatedStorageContext(appContext, testRoot)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .setQueryCallback(
                { sql, _ ->
                    if (cancelAtEnd != null && sql.contains("`document_ocr_artifacts`") && sql.startsWith("INSERT")) {
                        insideOcrWrite = true
                    }
                    if (insideOcrWrite && sql.startsWith("END TRANSACTION")) {
                        insideOcrWrite = false
                        cancelAtEnd?.cancel()
                    }
                },
                Executor { it.run() }
            )
            .build()
        repository = documentsRepository(context)
    }

    @After
    fun tearDown() {
        database.close()
        testRoot.deleteRecursively()
    }

    @Test
    fun theDaoReportsTheCancellationAfterTheOcrRowChanged() = runBlocking {
        val outcomes = (1..RUNS).map { run ->
            val id = insertDocument(run)
            val ended = cancelledAtTheEnd {
                database.documentsDao().updateOcrSuccessWithArtifact(
                    id = id,
                    text = "text $run",
                    category = null,
                    suggestedName = null,
                    analysisType = null,
                    analysisIssuer = null,
                    analysisDate = null,
                    analysisConfidence = null,
                    analysisSignalFingerprint = null,
                    namingFinalPrivacyBand = null,
                    namingSuppressedFieldCount = 0,
                    suggestedNameBasis = null,
                    artifact = DocumentOcrArtifactEntity(
                        documentId = id,
                        status = DocumentOcrArtifactStatus.READY,
                        artifactVersion = 1,
                        layoutVersion = 1,
                        readingOrderVersion = 1,
                        derivedTextVersion = 1,
                        layoutHash = "layout-$run",
                        createdAt = NOW,
                        updatedAt = NOW
                    ),
                    derivedCache = null
                )
            }
            val rowChanged = database.documentOcrArtifactDao().getByDocumentId(id)?.layoutHash == "layout-$run"
            Outcome(rowChanged = rowChanged, returned = ended.returned, cancelled = ended.cancelled)
        }

        assertEquals(
            "every run: the row changed, and the caller saw a cancellation instead of a return",
            List(RUNS) { Outcome(rowChanged = true, returned = false, cancelled = true) },
            outcomes
        )
    }

    @Test
    fun aCancellationAfterTheCommitLeavesExactlyTheFilesTheRowNames() = runBlocking {
        val outcomes = (1..RUNS).map { run ->
            val id = insertDocument(run)
            writeResult(id, "earlier $run")
            val earlierFiles = filesNamedBy(id)

            val ended = cancelledAtTheEnd { writeResult(id, "new $run") }
            val named = filesNamedBy(id)
            FileOutcome(
                rowChanged = database.documentOcrArtifactDao().getByDocumentId(id)?.layoutHash == "layout new $run",
                namedFilesPresent = named.isNotEmpty() && named.all(File::exists),
                earlierFilesRemoved = earlierFiles.none(File::exists),
                cancelled = ended.cancelled
            )
        }

        assertEquals(
            "every run: the new row's files are on disk, the earlier ones are gone, the caller was cancelled",
            List(RUNS) {
                FileOutcome(rowChanged = true, namedFilesPresent = true, earlierFilesRemoved = true, cancelled = true)
            },
            outcomes
        )
    }

    private data class Outcome(val rowChanged: Boolean, val returned: Boolean, val cancelled: Boolean)

    private data class FileOutcome(
        val rowChanged: Boolean,
        val namedFilesPresent: Boolean,
        val earlierFilesRemoved: Boolean,
        val cancelled: Boolean
    )

    private data class Ended(val returned: Boolean, val cancelled: Boolean)

    private suspend fun cancelledAtTheEnd(write: suspend () -> Unit): Ended {
        var returned = false
        val caller = coroutineScope {
            launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
                write()
                returned = true
            }.also { job ->
                cancelAtEnd = job
                job.start()
                job.join()
                cancelAtEnd = null
                insideOcrWrite = false
            }
        }
        return Ended(returned = returned, cancelled = caller.isCancelled)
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

    private suspend fun filesNamedBy(id: Long): List<File> {
        val artifact = database.documentOcrArtifactDao().getByDocumentId(id)
        val cache = database.documentsDao().getOcrDerivedCacheByDocumentId(id)
        return listOfNotNull(
            artifact?.layoutJson,
            artifact?.extractedTextSnapshot,
            artifact?.qualitySummaryJson,
            cache?.entitiesJson,
            cache?.segmentsJson
        ).map(::File)
    }

    private suspend fun writeResult(id: Long, text: String) {
        repository.updateOcrSuccessWithArtifact(
            id = id,
            text = text,
            category = null,
            suggestedName = null,
            analysisType = null,
            analysisIssuer = null,
            analysisDate = null,
            analysisConfidence = null,
            artifact = result(text),
            derivedCache = cache(text)
        )
    }

    private fun result(text: String) = OcrArtifactWrite(
        status = DocumentOcrArtifactStatus.READY,
        errorCode = null,
        needsReprocess = false,
        lastProcessedAt = NOW,
        sourceKind = "OCR",
        engine = "ML_KIT_TEXT_RECOGNITION_LATIN",
        engineVersion = "bundled-latin-v1",
        artifactVersion = 1,
        layoutVersion = 1,
        readingOrderVersion = 1,
        derivedTextVersion = 1,
        layoutHash = "layout $text",
        extractedTextHash = "hash $text",
        qualitySummaryJson = null,
        layoutJson = """{"layout":"$text"}""",
        extractedTextSnapshot = text
    )

    private fun cache(text: String) = OcrDerivedCacheWrite(
        sourceLayoutHash = "layout $text",
        entityExtractorVersion = 1,
        segmenterVersion = 0,
        intelligenceVersion = 0,
        entitiesJson = """{"entities":"$text"}""",
        segmentsJson = null,
        smartSummaryJson = null
    )

    private fun documentsRepository(context: Context): DocumentsRepositoryImpl {
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = PdfFileManager(context),
            cipher = DocumentEnvelopeCipher(StaticKey)
        )
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        val locators = LegacyArtifactLocatorResolver(registry)
        val paths = DocumentArtifactPaths(
            locators = locators,
            readPaths = ArtifactReadPathResolver(
                locators = locators,
                materializedPaths = ArtifactStoragePathResolver(registry, store),
                materialization = object : ArtifactMaterializationScheduler {
                    override fun enqueue() = Unit
                }
            )
        )
        return DocumentsRepositoryImpl(
            dao = database.documentsDao(),
            artifactDao = database.documentOcrArtifactDao(),
            documentStore = store,
            artifactPaths = paths,
            pdfSelector = DocumentPdfSelector(database.documentsDao(), DocumentArtifactRefs(locators, registry), paths, store, dispatchers),
            autoBackupScheduler = object : AutoBackupScheduler {
                override fun enqueueNewPdf(documentId: Long) = Unit
            },
            // An OCR write never deletes a document; reaching the deleter is a failure.
            documentDeleter = object : DocumentDeleter {
                override suspend fun delete(documentId: Long) = error("OCR write must not delete $documentId")
                override suspend fun delete(documentIds: Collection<Long>) = error("OCR write must not delete $documentIds")
                override suspend fun deleteExpiredDraft(documentId: Long, cutoffMillis: Long) =
                    error("OCR write must not delete draft $documentId")
            },
            dispatchers = dispatchers
        )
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
        const val RUNS = 50
        const val NOW = 7_000L
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
    }
}
