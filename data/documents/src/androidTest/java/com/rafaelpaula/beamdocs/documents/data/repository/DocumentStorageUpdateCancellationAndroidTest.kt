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
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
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
 * What the envelope storage migration sees when its worker is cancelled as the storage write ends.
 *
 * The migration (`MigrateExistingDocumentStorageUseCase`, in `:app`) decides from how
 * [DocumentsRepositoryImpl.updateDocumentStorage] ends. Here the caller is cancelled through the
 * query callback at the `END TRANSACTION` that closes that method's own `UPDATE`, against real Room,
 * and each run records whether the row changed and how the call ended. A fake can only imitate this
 * order; the use-case tests model exactly what is measured here.
 */
@RunWith(AndroidJUnit4::class)
class DocumentStorageUpdateCancellationAndroidTest {

    private lateinit var testRoot: File
    private lateinit var database: AppDatabase
    private lateinit var repository: DocumentsRepositoryImpl

    @Volatile private var cancelAtEnd: Job? = null
    @Volatile private var insideStorageWrite = false

    @Before
    fun setUp() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-storage-update-${UUID.randomUUID()}").also(File::mkdirs)
        val context = IsolatedStorageContext(appContext, testRoot)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .setQueryCallback(
                { sql, _ ->
                    if (sql.startsWith("UPDATE documents SET fileUri")) insideStorageWrite = true
                    if (insideStorageWrite && sql.startsWith("END TRANSACTION")) {
                        insideStorageWrite = false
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
    fun theRepositoryReportsTheCancellationAfterTheRowChanged() = runBlocking {
        val outcomes = (1..RUNS).map { run ->
            measure(run) { id, pdf, thumbnail -> repository.updateDocumentStorage(id, pdf, thumbnail) }
        }

        assertEquals(
            "every run: the row changed, and the caller saw a cancellation instead of a return",
            List(RUNS) { Outcome(rowChanged = true, returned = false, cancelled = true) },
            outcomes
        )
    }

    @Test
    fun theDaoAloneAlsoReportsTheCancellationAfterTheRowChanged() = runBlocking {
        val outcomes = (1..RUNS).map { run ->
            measure(run) { id, pdf, thumbnail ->
                database.documentsDao().updateDocumentStorage(
                    id = id,
                    expectedFileUri = "/legacy/plain-$run.pdf",
                    expectedThumbnailUri = "/legacy/plain-$run.jpg",
                    fileUri = pdf,
                    thumbnailUri = thumbnail
                )
            }
        }

        assertEquals(
            "every run: the row changed, and the caller saw a cancellation instead of a return",
            List(RUNS) { Outcome(rowChanged = true, returned = false, cancelled = true) },
            outcomes
        )
    }

    private data class Outcome(val rowChanged: Boolean, val returned: Boolean, val cancelled: Boolean)

    private suspend fun measure(
        run: Int,
        write: suspend (id: Long, pdf: String, thumbnail: String) -> Unit
    ): Outcome {
        val id = database.documentsDao().insert(
            DocumentEntity(
                fileName = "Synthetic $run.pdf",
                fileUri = "/legacy/plain-$run.pdf",
                thumbnailUri = "/legacy/plain-$run.jpg",
                createdAt = NOW,
                pageCount = 1
            )
        )
        var returned = false
        val caller = coroutineScope {
            launch(Dispatchers.Default, start = CoroutineStart.LAZY) {
                write(id, "/secure/copy-$run.bdpdf", "/secure/copy-$run.bdthumb")
                returned = true
            }.also { job ->
                cancelAtEnd = job
                job.start()
                job.join()
                cancelAtEnd = null
            }
        }
        val row = requireNotNull(database.documentsDao().getById(id))
        return Outcome(
            rowChanged = row.fileUri == "/secure/copy-$run.bdpdf" && row.thumbnailUri == "/secure/copy-$run.bdthumb",
            returned = returned,
            cancelled = caller.isCancelled
        )
    }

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
            // A storage write never deletes a document; reaching the deleter is a failure.
            documentDeleter = object : DocumentDeleter {
                override suspend fun delete(documentId: Long) = error("storage write must not delete $documentId")
                override suspend fun delete(documentIds: Collection<Long>) = error("storage write must not delete $documentIds")
                override suspend fun deleteExpiredDraft(documentId: Long, cutoffMillis: Long) =
                    error("storage write must not delete draft $documentId")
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
