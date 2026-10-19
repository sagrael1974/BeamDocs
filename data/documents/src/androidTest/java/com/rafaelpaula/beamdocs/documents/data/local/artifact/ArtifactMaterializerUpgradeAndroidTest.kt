package com.rafaelpaula.beamdocs.documents.data.local.artifact

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.AndroidLegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Entry proof for 4F: a physical pre-ref upgrade reaches the current schema version with its
 * source bytes preserved in escrow, then drains them under the real envelope store.
 */
@RunWith(AndroidJUnit4::class)
class ArtifactMaterializerUpgradeAndroidTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    private lateinit var context: Context
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private var database: AppDatabase? = null
    private var legacyPdfPath: String? = null
    private var legacyThumbnailPath: String? = null
    private val createdStoragePaths = mutableListOf<String>()

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(TEST_DATABASE)
        pdfFileManager = PdfFileManager(context)
        documentStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
        )
    }

    @After
    fun tearDown() {
        database?.close()
        context.deleteDatabase(TEST_DATABASE)
        listOfNotNull(legacyPdfPath, legacyThumbnailPath)
            .plus(createdStoragePaths)
            .forEach(documentStore::deleteArtifact)
    }

    @Test
    fun upgrade23To30MaterializesRealPdfAndThumbnailAndDrainsPendingRegistry() = runBlocking {
        val legacyPdf = createLegacyPdf()
        val legacyThumbnail = requireNotNull(documentStore.generateThumbnail(legacyPdf))
        legacyPdfPath = legacyPdf
        legacyThumbnailPath = legacyThumbnail
        val smartSummary = requireNotNull(
            documentStore.saveTextArtifact(1L, SecureTextArtifactKind.OCR_DERIVED_SMART_SUMMARY, "summary")
        )
        createdStoragePaths += smartSummary

        helper.createDatabase(TEST_DATABASE, 23).apply {
            execSQL(
                """
                INSERT INTO documents (
                    id, fileName, fileUri, thumbnailUri, createdAt, pageCount, ocrStatus,
                    requiresSignature, sourceType, namingSuppressedFieldCount, isFavorite, isPending,
                    nameSource
                ) VALUES (
                    1, 'migration-proof.pdf', '$legacyPdf', '$legacyThumbnail',
                    100, 1, 'DONE', 0, 'scan', 0, 0, 0, 'GENERATED'
                )
                """.trimIndent()
            )
            execSQL(
                "INSERT INTO document_ocr_derived_caches (documentId, sourceLayoutHash, entityExtractorVersion, segmenterVersion, intelligenceVersion, smartSummaryJson, createdAt, updatedAt) " +
                    "VALUES (1, 'hash', 1, 1, 1, '$smartSummary', 100, 100)"
            )
            close()
        }

        helper.runMigrationsAndValidate(
            TEST_DATABASE,
            30,
            true,
            AppDatabase.MIGRATION_23_24,
            AppDatabase.MIGRATION_24_25,
            AppDatabase.MIGRATION_25_26,
            AppDatabase.MIGRATION_26_27,
            AppDatabase.MIGRATION_27_28,
            AppDatabase.MIGRATION_28_29,
            AppDatabase.MIGRATION_29_30
        ).close()

        // The ladder above stops at 30 because 30 is where the materialisation this test is about
        // finishes. Opening the database still has to reach the current version, the way the app
        // does, so the remaining migrations come from the shared list rather than a second ladder
        // that would need extending on every bump.
        val openedDatabase = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DATABASE)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        database = openedDatabase
        assertEquals(1, openedDatabase.artifactEscrowDao().pendingSmartSummaryCleanup(8).size)
        val smartCleanup = SmartSummaryCleanup(
            records = RoomSmartSummaryCleanupStore(openedDatabase.artifactEscrowDao()),
            documentStore = documentStore,
            dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        )
        assertEquals(1, smartCleanup.runBatch().deleted)
        assertEquals(0, smartCleanup.runBatch().deleted)
        assertFalse(File(smartSummary).exists())
        val materializer = ArtifactMaterializer(
            records = RoomArtifactMaterializationStore(
                database = openedDatabase,
                registryDao = openedDatabase.artifactRegistryDao(),
                escrowDao = openedDatabase.artifactEscrowDao(),
                documentsDao = openedDatabase.documentsDao(),
                ownerReferences = openedDatabase.artifactOwnerReferenceDao(),
                targetPolicy = LegacyDeletionTargetPolicy(AndroidLegacyDeletionStorageLayout(context))
            ),
            documentStore = documentStore,
            dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        )

        val result = materializer.materializeBatch()

        assertEquals(2, result.materialized)
        assertEquals(0, result.missing)
        assertEquals(0, result.failed)
        assertEquals(0, result.processablePending)
        assertEquals(0, result.stagingPending)
        assertFalse(openedDatabase.artifactRegistryDao().existsInState(ArtifactState.MIGRATION_PENDING.name))
        assertFalse(File(legacyPdf).exists())
        assertFalse(File(legacyThumbnail).exists())

        val migratedDocument = requireNotNull(openedDatabase.documentsDao().getById(1L))
        val pdfRef = requireNotNull(
            ArtifactRefCodec.decodeOrNull(migratedDocument.fileUri, ArtifactKind.DOCUMENT_PDF)
        )
        val thumbnailRef = requireNotNull(
            ArtifactRefCodec.decodeOrNull(migratedDocument.thumbnailUri, ArtifactKind.DOCUMENT_THUMBNAIL)
        )
        val pdfRecord = requireNotNull(openedDatabase.artifactRegistryDao().getById(pdfRef.id.value))
        val thumbnailRecord = requireNotNull(
            openedDatabase.artifactRegistryDao().getById(thumbnailRef.id.value)
        )
        assertEquals(ArtifactState.REGISTERED.name, pdfRecord.state)
        assertEquals(ArtifactState.REGISTERED.name, thumbnailRecord.state)
        assertNull(pdfRecord.ownerType)
        assertNull(pdfRecord.ownerId)
        assertNull(thumbnailRecord.ownerType)
        assertNull(thumbnailRecord.ownerId)

        val migratedPdfPath = requireNotNull(
            documentStore.artifactPath(requireNotNull(pdfRecord.storageKey), ArtifactKind.DOCUMENT_PDF)
        )
        val migratedThumbnailPath = requireNotNull(
            documentStore.artifactPath(
                requireNotNull(thumbnailRecord.storageKey),
                ArtifactKind.DOCUMENT_THUMBNAIL
            )
        )
        createdStoragePaths += migratedPdfPath
        createdStoragePaths += migratedThumbnailPath
        assertTrue(documentStore.validatePdf(migratedPdfPath) is PdfValidationResult.Valid)
        assertTrue(File(documentStore.readableThumbnailPath(migratedThumbnailPath)).isFile)
    }

    private fun createLegacyPdf(): String {
        val plainPdf = File(context.cacheDir, "artifact-materializer-upgrade-source.pdf")
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        plainPdf.outputStream().use(document::writeTo)
        document.close()
        return requireNotNull(documentStore.securePdf(plainPdf.absolutePath))
    }

    private companion object {
        const val TEST_DATABASE = "beamdocs-artifact-materializer-upgrade-test"
    }
}
