package com.rafaelpaula.beamdocs.documents.data.repository

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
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
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A ref committed while the storage migration is between its check and its write must survive.
 *
 * The migration worker and the materializer or thumbnail repair run at the same start of the app, so
 * the order is real. The racing commit lands right after the repository read the row, against real
 * Room, and the row is asked what is left.
 */
@RunWith(AndroidJUnit4::class)
class DocumentStorageUpdateRaceAndroidTest {

    private lateinit var testRoot: File
    private lateinit var database: AppDatabase
    private lateinit var repository: DocumentsRepositoryImpl
    @Volatile private var afterRead: (suspend (Long) -> Unit)? = null

    @Before
    fun setUp() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-storage-race-${UUID.randomUUID()}").also(File::mkdirs)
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
    fun aThumbnailRefCommittedAfterTheCheckSurvivesTheStorageWrite() = runBlocking {
        val id = insertLegacyDocument()
        val ref = encodedRef(ArtifactKind.DOCUMENT_THUMBNAIL)
        afterRead = { database.documentsDao().replaceThumbnail(it, LEGACY_THUMBNAIL, ref) }

        val refused = runCatching { repository.updateDocumentStorage(id, SECURE_PDF, SECURE_THUMBNAIL) }

        assertNotNull("the write must be refused, or the caller deletes its source", refused.exceptionOrNull())
        val row = requireNotNull(database.documentsDao().getById(id))
        assertEquals(ref, row.thumbnailUri)
        assertEquals(LEGACY_PDF, row.fileUri)
    }

    @Test
    fun aPdfRefCommittedAfterTheCheckSurvivesTheStorageWrite() = runBlocking {
        val id = insertLegacyDocument()
        val ref = encodedRef(ArtifactKind.DOCUMENT_PDF)
        afterRead = { database.documentsDao().adoptPdfRef(it, LEGACY_PDF, ref) }

        val refused = runCatching { repository.updateDocumentStorage(id, SECURE_PDF, SECURE_THUMBNAIL) }

        assertNotNull("the write must be refused, or the caller deletes its source", refused.exceptionOrNull())
        val row = requireNotNull(database.documentsDao().getById(id))
        assertEquals(ref, row.fileUri)
        assertEquals(LEGACY_THUMBNAIL, row.thumbnailUri)
    }

    @Test
    fun anUndisturbedRowTakesTheStorageWrite() = runBlocking {
        val id = insertLegacyDocument()

        repository.updateDocumentStorage(id, SECURE_PDF, SECURE_THUMBNAIL)

        val row = requireNotNull(database.documentsDao().getById(id))
        assertEquals(SECURE_PDF, row.fileUri)
        assertEquals(SECURE_THUMBNAIL, row.thumbnailUri)
    }

    @Test
    fun aRowWithoutAThumbnailTakesTheStorageWrite() = runBlocking {
        val id = insertLegacyDocument(thumbnail = null)

        repository.updateDocumentStorage(id, SECURE_PDF, null)

        val row = requireNotNull(database.documentsDao().getById(id))
        assertEquals(SECURE_PDF, row.fileUri)
        assertEquals(null, row.thumbnailUri)
    }

    private suspend fun insertLegacyDocument(thumbnail: String? = LEGACY_THUMBNAIL): Long =
        database.documentsDao().insert(
            DocumentEntity(
                fileName = "Synthetic.pdf",
                fileUri = LEGACY_PDF,
                thumbnailUri = thumbnail,
                createdAt = NOW,
                pageCount = 1
            )
        )

    private fun encodedRef(kind: ArtifactKind): String =
        ArtifactRefCodec.encode(kind.refOf(RandomArtifactIdFactory.newId()))

    /** Lets the racing commit land once, right after the repository read the row. */
    private fun racingDao(): DocumentsDao {
        val real = database.documentsDao()
        return object : DocumentsDao by real {
            override suspend fun getById(id: Long): DocumentEntity? {
                val row = real.getById(id)
                afterRead?.let { land ->
                    afterRead = null
                    land(id)
                }
                return row
            }
        }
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
            dao = racingDao(),
            artifactDao = database.documentOcrArtifactDao(),
            documentStore = store,
            artifactPaths = paths,
            pdfSelector = DocumentPdfSelector(
                database.documentsDao(),
                DocumentArtifactRefs(locators, registry),
                paths,
                store,
                dispatchers
            ),
            autoBackupScheduler = object : AutoBackupScheduler {
                override fun enqueueNewPdf(documentId: Long) = Unit
            },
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
        const val NOW = 7_000L
        const val LEGACY_PDF = "/legacy/plain.pdf"
        const val LEGACY_THUMBNAIL = "/legacy/plain.jpg"
        const val SECURE_PDF = "/secure/copy.bdpdf"
        const val SECURE_THUMBNAIL = "/secure/copy.bdthumb"
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
    }
}
