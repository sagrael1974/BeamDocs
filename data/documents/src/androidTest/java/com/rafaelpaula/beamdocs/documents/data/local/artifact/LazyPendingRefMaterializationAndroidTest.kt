package com.rafaelpaula.beamdocs.documents.data.local.artifact

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.AndroidLegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import java.io.File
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
 * A document saved after the 26 -> 27 upgrade still names its PDF by legacy path, and its source ref
 * is minted on first read with no escrow. A revision payload is bound to that source ref, so the
 * ref must survive the materialiser: it used to commit the row as `MISSING`, drop the back-reference
 * and leave the path in place, and the next read minted a new ref the payload no longer matched.
 */
@RunWith(AndroidJUnit4::class)
class LazyPendingRefMaterializationAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
    private val createdPaths = mutableListOf<String>()

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        documentStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = PdfFileManager(context),
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
        )
    }

    @After
    fun tearDown() {
        database.close()
        createdPaths.forEach(documentStore::deleteArtifact)
    }

    @Test
    fun revisionSourceRefSurvivesMaterializationOfALegacyDocument() = runBlocking {
        val legacyPdf = createLegacyPdf()
        insertRevisedDocument(DOCUMENT_ID, legacyPdf)
        val selector = selector()
        val sourceBefore = requireNotNull(selector.revisionSnapshot(DOCUMENT_ID)).source

        val result = materializer().materializeBatch()

        assertEquals(1, result.materialized)
        assertEquals(0, result.missing)
        assertEquals(0, result.processablePending)
        val row = requireNotNull(database.documentsDao().getById(DOCUMENT_ID))
        assertEquals(ArtifactRefCodec.encode(sourceBefore), row.fileUri)
        assertEquals(sourceBefore, requireNotNull(selector.revisionSnapshot(DOCUMENT_ID)).source)
        val record = requireNotNull(database.artifactRegistryDao().getById(sourceBefore.id.value))
        assertEquals(ArtifactState.REGISTERED.name, record.state)
        val migratedPath = requireNotNull(
            documentStore.artifactPath(requireNotNull(record.storageKey), ArtifactKind.DOCUMENT_PDF)
        )
        createdPaths += migratedPath
        assertTrue(documentStore.validatePdf(migratedPath) is PdfValidationResult.Valid)
        assertFalse(File(legacyPdf).exists())
        assertEquals(0, materializer().materializeBatch().missing)
    }

    @Test
    fun aLegacyFileAnotherDocumentStillNamesIsKept() = runBlocking {
        val legacyPdf = createLegacyPdf()
        insertRevisedDocument(DOCUMENT_ID, legacyPdf)
        insertRevisedDocument(OTHER_DOCUMENT_ID, legacyPdf)
        val sourceBefore = requireNotNull(selector().revisionSnapshot(DOCUMENT_ID)).source

        val result = materializer().materializeBatch()

        assertEquals(1, result.materialized)
        val record = requireNotNull(database.artifactRegistryDao().getById(sourceBefore.id.value))
        createdPaths += requireNotNull(
            documentStore.artifactPath(requireNotNull(record.storageKey), ArtifactKind.DOCUMENT_PDF)
        )
        assertTrue(File(legacyPdf).exists())
        assertEquals(legacyPdf, requireNotNull(database.documentsDao().getById(OTHER_DOCUMENT_ID)).fileUri)
    }

    private suspend fun insertRevisedDocument(id: Long, legacyPdf: String) {
        database.documentsDao().insert(
            DocumentEntity(
                id = id, fileName = "Document.pdf", fileUri = legacyPdf, thumbnailUri = null,
                createdAt = 1, pageCount = 1, revisionNumber = 3,
                currentPdfRef = ArtifactRefCodec.encode(DocumentPdfRef(RandomArtifactIdFactory.newId())),
                editingPayloadRef = ArtifactRefCodec.encode(DocumentTextArtifactRef(RandomArtifactIdFactory.newId()))
            )
        )
    }

    private fun selector(): DocumentPdfSelector {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        val locators = LegacyArtifactLocatorResolver(registry, database.artifactEscrowDao())
        val paths = DocumentArtifactPaths(
            locators,
            ArtifactReadPathResolver(locators, ArtifactStoragePathResolver(registry, documentStore), noMaterialization)
        )
        return DocumentPdfSelector(
            database.documentsDao(), DocumentArtifactRefs(locators, registry), paths, documentStore, dispatchers
        )
    }

    private fun materializer() = ArtifactMaterializer(
        records = RoomArtifactMaterializationStore(
            database = database,
            registryDao = database.artifactRegistryDao(),
            escrowDao = database.artifactEscrowDao(),
            documentsDao = database.documentsDao(),
            ownerReferences = database.artifactOwnerReferenceDao(),
            targetPolicy = LegacyDeletionTargetPolicy(AndroidLegacyDeletionStorageLayout(context))
        ),
        documentStore = documentStore,
        dispatchers = dispatchers
    )

    private fun createLegacyPdf(): String {
        val plainPdf = File(context.cacheDir, "lazy-pending-ref-source.pdf")
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        plainPdf.outputStream().use(document::writeTo)
        document.close()
        return requireNotNull(documentStore.securePdf(plainPdf.absolutePath)).also { createdPaths += it }
    }

    private companion object {
        const val DOCUMENT_ID = 32L
        const val OTHER_DOCUMENT_ID = 33L
    }
}
