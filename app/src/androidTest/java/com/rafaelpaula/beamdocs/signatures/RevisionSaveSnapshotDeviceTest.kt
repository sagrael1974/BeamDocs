package com.rafaelpaula.beamdocs.signatures

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.BdbakDeviceRestoreWiring
import com.rafaelpaula.beamdocs.backup.encryptedDocumentFrom
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRestoreResult
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.signatures.data.DefaultCommittedRevisionSource
import com.rafaelpaula.beamdocs.signatures.data.DefaultRevisionPublisher
import com.rafaelpaula.beamdocs.signatures.data.DocumentRevisionSigningRepository
import com.rafaelpaula.beamdocs.signatures.data.OverlaySigningStrategy
import com.rafaelpaula.beamdocs.signatures.data.PageLayoutPdfWriter
import com.rafaelpaula.beamdocs.signatures.data.PdfBoxInitializer
import com.rafaelpaula.beamdocs.signatures.data.PdfRevisionRenderer
import com.rafaelpaula.beamdocs.signatures.data.RasterSigningStrategy
import com.rafaelpaula.beamdocs.signatures.data.SourcePdfStamper
import com.rafaelpaula.beamdocs.signatures.data.StampBitmapLoader
import com.rafaelpaula.beamdocs.signatures.data.TextStampRenderer
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Revision save wipe AC7 (I2): a signature new to the session, saved through the production
 * revision save, renderer and `DocumentRevisionCommitter` over Room and the Keystore store. The
 * save zeroes the PNG it loaded once it leaves, yet the snapshot the committed row references
 * decrypts byte for byte to the fixture: the commit wrote it before the wipe. Synthetic data only.
 */
@RunWith(AndroidJUnit4::class)
class RevisionSaveSnapshotDeviceTest {
    private val wiring = BdbakDeviceRestoreWiring()
    private val appContext: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val testRoot = File(appContext.filesDir, "qa-revision-save-snapshot-${UUID.randomUUID()}")
    private val context = BdbakDeviceRestoreWiring.IsolatedStorageContext(appContext, testRoot)

    @After
    fun tearDown() {
        wiring.close()
        testRoot.deleteRecursively()
    }

    @Test
    fun aNewSignatureIsCommittedIntactAndTheSessionCopyIsWiped() = runBlocking<Unit> {
        val database = wiring.database(context)
        val store = wiring.secureStore(context)
        val signatures = wiring.signatures(context)
        val fixture = syntheticSignaturePng()
        assertEquals(SavedSignatureRestoreResult.RESTORED, signatures.restoreDefaultIfAbsent(fixture.copyOf()))
        val ref = requireNotNull(signatures.getDefaultSignature()).ref
        val loaded = mutableListOf<ByteArray>()
        val recordingSignatures = object : SavedSignatureRepository by signatures {
            override suspend fun loadSignatureBytes(ref: String): ByteArray? =
                signatures.loadSignatureBytes(ref)?.also { loaded += it }
        }
        val documentId = committedDocument(database, store)
        val (selector, _) = wiring.pdfAccess(database, store)
        val reader = wiring.revisionAssets(database, store, selector)
        val logger = PrivacyLogger()
        val dispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)
        val overlay = OverlaySigningStrategy(PdfBoxInitializer(appContext, logger), dispatchers)
        val stamper = SourcePdfStamper(
            documentStore = store,
            stampBitmapLoader = StampBitmapLoader(recordingSignatures, TextStampRenderer(dispatchers)),
            overlaySigningStrategy = overlay,
            rasterSigningStrategy = RasterSigningStrategy(dispatchers),
            pageLayoutPdfWriter = PageLayoutPdfWriter(PdfBoxInitializer(appContext, logger), overlay, dispatchers),
            privacyLogger = logger
        )
        val repository = DocumentRevisionSigningRepository(
            documentsRepository = wiring.documentsRepository(database, store),
            revisions = DefaultCommittedRevisionSource(reader),
            renderer = PdfRevisionRenderer(selector, stamper, store, logger, dispatchers),
            publisher = DefaultRevisionPublisher(wiring.revisionCommitter(database, store)),
            savedSignatures = recordingSignatures,
            privacyLogger = logger
        )

        val outcome = repository.saveRevision(
            documentId,
            expectedRevision = 0,
            layout = PageLayout.identity(1),
            elements = listOf(RevisionElement(1, StampContent.Signature(ref), SignaturePlacement(0, .2f, .3f, .3f), 2f))
        )

        assertTrue("saved: $outcome", outcome is RevisionSaveOutcome.Saved)
        assertEquals(1L, (outcome as RevisionSaveOutcome.Saved).revision)
        assertTrue("the save zeroed the PNG it loaded", loaded.single().all { it == 0.toByte() })
        val committed = (reader.read(documentId) as CommittedRevisionRead.Read).revision
        assertEquals(1L, committed.revision)
        assertNotNull("the row references a signature snapshot", committed.signature)
        assertArrayEquals("the committed snapshot is the fixture, not zeros", fixture, committed.signaturePng)
        committed.signaturePng?.fill(0)
        committed.elements?.fill(0)
    }

    /** Commits a one-page synthetic PDF the way a save does; returns its row id. */
    private suspend fun committedDocument(
        database: AppDatabase,
        store: EncryptedSecureDocumentStore
    ): Long {
        val plain = File(context.filesDir, "revision-save-source.pdf")
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        page.canvas.drawText("Synthetic revision source", 72f, 72f, Paint().apply { color = Color.BLACK; textSize = 18f })
        document.finishPage(page)
        plain.outputStream().use(document::writeTo)
        document.close()
        val secured = store.encryptedDocumentFrom(plain)
        var id = 0L
        val row = DocumentEntity(
            fileName = "Synthetic form.pdf", fileUri = "", thumbnailUri = null, createdAt = 1, pageCount = 1,
            nameSource = DocumentNameSource.USER, sourceType = SOURCE_TYPE_IMPORT
        )
        val result = wiring.committer(database, store).commit(secured, thumbnailSourcePath = null) { pdfRef, _ ->
            id = database.documentsDao().insert(row.copy(fileUri = pdfRef))
        }
        check(result is DocumentCommitResult.Committed) { "the synthetic document was not committed" }
        return id
    }

    /** A synthetic stroke on a transparent canvas: no real signature. */
    private fun syntheticSignaturePng(): ByteArray {
        val bitmap = Bitmap.createBitmap(160, 80, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawLine(10f, 60f, 150f, 20f, Paint().apply { color = Color.BLUE; strokeWidth = 5f })
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }
}
