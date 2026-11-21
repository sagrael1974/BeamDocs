package com.rafaelpaula.beamdocs.documents.data.repository

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreation
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationRequest
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import java.io.File
import java.util.UUID
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Free limit through the two creation roles against real Room (B1 criterion 6). The limit is
 * decided inside the DAO transaction, so the proof is the table itself: at the limit the committed
 * count does not grow, a pending scan stays pending and an A4 copy writes no row. One step below
 * the limit both paths succeed, so the refusal is the limit and not a broken write.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCreationLimitAndroidTest {

    private lateinit var testRoot: File
    private lateinit var database: AppDatabase
    private lateinit var repository: DocumentsRepositoryImpl
    private val backupEnqueues = mutableListOf<Long>()

    private val pendingDocuments: PendingDocuments get() = repository
    private val documentCreation: DocumentCreation get() = repository

    @Before
    fun setUp() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-creation-limit-${UUID.randomUUID()}").also(File::mkdirs)
        val context = IsolatedStorageContext(appContext, testRoot)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = documentsRepository(context)
    }

    @After
    fun tearDown() {
        database.close()
        testRoot.deleteRecursively()
    }

    @Test
    fun savingAPendingScanAtTheFreeLimitIsRefusedAndTheCountDoesNotGrow() = runBlocking {
        seedCommitted(LIMIT)
        val pendingId = insertPending()

        val result = pendingDocuments.commitPendingDocumentWithinLimit(pendingId, FREE)

        assertEquals(DocumentCreationResult.LimitReached, result)
        assertEquals(LIMIT, committedCount())
        assertTrue("the scan stays a pending draft", database.documentsDao().getById(pendingId)!!.isPending)
        assertEquals(emptyList<Long>(), backupEnqueues)
    }

    @Test
    fun savingAPendingScanBelowTheFreeLimitCommitsIt() = runBlocking {
        seedCommitted(LIMIT - 1)
        val pendingId = insertPending()

        val result = pendingDocuments.commitPendingDocumentWithinLimit(pendingId, FREE)

        assertEquals(DocumentCreationResult.Committed(pendingId), result)
        assertEquals(LIMIT, committedCount())
        assertEquals(listOf(pendingId), backupEnqueues)
    }

    @Test
    fun anA4CopyAtTheFreeLimitIsRefusedAndWritesNoRow() = runBlocking {
        seedCommitted(LIMIT)
        val rowsBefore = rowCount()

        val result = documentCreation.createDocumentWithinLimit(copyRequest(), FREE)

        assertEquals(DocumentCreationResult.LimitReached, result)
        assertEquals(LIMIT, committedCount())
        assertEquals(rowsBefore, rowCount())
        assertEquals(emptyList<Long>(), backupEnqueues)
    }

    @Test
    fun anA4CopyBelowTheFreeLimitWritesOneCommittedRow() = runBlocking {
        seedCommitted(LIMIT - 1)
        val rowsBefore = rowCount()

        val result = documentCreation.createDocumentWithinLimit(copyRequest(), FREE)

        assertTrue(result is DocumentCreationResult.Created)
        assertEquals(LIMIT, committedCount())
        assertEquals(rowsBefore + 1, rowCount())
    }

    private suspend fun seedCommitted(count: Int) {
        repeat(count) { index ->
            database.documentsDao().insert(entity(fileName = "seed-$index.pdf", isPending = false))
        }
    }

    private suspend fun insertPending(): Long =
        database.documentsDao().insert(entity(fileName = "pending.pdf", isPending = true))

    private suspend fun committedCount(): Int = database.documentsDao().getCommittedCount()

    private fun rowCount(): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM documents").use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private fun entity(fileName: String, isPending: Boolean) = DocumentEntity(
        fileName = fileName,
        fileUri = "synthetic/$fileName",
        thumbnailUri = null,
        createdAt = NOW,
        pageCount = 1,
        isPending = isPending
    )

    private fun copyRequest() = DocumentCreationRequest(
        fileName = "copy-a4.pdf",
        fileUri = "synthetic/copy-a4.pdf",
        thumbnailUri = null,
        pageCount = 1
    )

    private fun documentsRepository(context: Context): DocumentsRepositoryImpl {
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock),
            cipher = DocumentEnvelopeCipher(StaticKey),
            clock = SystemDefaultZoneClock,
            monotonic = TimeSource.Monotonic
        )
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val locators = LegacyArtifactLocatorResolver()
        val paths = DocumentArtifactPaths(
            locators = locators,
            storagePaths = ArtifactStoragePathResolver(registry, store)
        )
        return DocumentsRepositoryImpl(
            dao = database.documentsDao(),
            artifactDao = database.documentOcrArtifactDao(),
            documentStore = store,
            artifactPaths = paths,
            pdfSelector = DocumentPdfSelector(database.documentsDao(), DocumentArtifactRefs(locators), paths, store, dispatchers),
            autoBackupScheduler = object : AutoBackupScheduler {
                override fun enqueueNewPdf(documentId: Long) {
                    backupEnqueues += documentId
                }
            },
            // Creating a document never deletes one; reaching the deleter is a failure.
            documentDeleter = object : DocumentDeleter {
                override suspend fun delete(documentId: Long) = error("creation must not delete $documentId")
                override suspend fun delete(documentIds: Collection<Long>) = error("creation must not delete $documentIds")
                override suspend fun deleteExpiredDraft(documentId: Long, cutoffMillis: Long) =
                    error("creation must not delete draft $documentId")
            },
            dispatchers = dispatchers,
            clock = SystemDefaultZoneClock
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
        const val LIMIT = 3
        const val NOW = 7_000L
        val FREE = DocumentCreationLimit.Free(maximumCommittedDocuments = LIMIT)
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
    }
}
