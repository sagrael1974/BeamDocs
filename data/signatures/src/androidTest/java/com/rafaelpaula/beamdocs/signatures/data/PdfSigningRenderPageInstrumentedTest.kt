package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EditingBaseStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import com.rafaelpaula.beamdocs.documents.domain.repository.SelectedDocumentPdf
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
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
 * Page tools R3a, AC13: [PdfSigningRepository.renderPage] (the Fill preview and signature-field
 * detection) renders the derived editing base for a reordered or rotated revision, and the raw
 * `EDITOR` source for the source layout. The fixture is synthetic, generated here and deleted.
 */
@RunWith(AndroidJUnit4::class)
class PdfSigningRenderPageInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)
    private val logger = PrivacyLogger()
    private lateinit var directory: File
    private lateinit var source: File
    private val purposes = mutableListOf<DocumentPdfPurpose>()

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(context)
        directory = File(context.cacheDir, "render-page-routing").apply { deleteRecursively(); mkdirs() }
        source = PageLayoutFixtures(directory).write(ProbePageKind.VECTOR, pageCount = 4, markedSource = 0)
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun renderPage_reads_the_base_for_a_layout_and_the_raw_source_otherwise() = runBlocking {
        val layout = requireNotNull(PageLayout.of(listOf(3, 0, 1, 2), listOf(0, 90, 0, 0)))
        val store = EditingBaseStore { File(directory, EditingBaseStore.DIRECTORY) }
        val withLayout = repository(CommittedLayout.Applied(1, layout), store)
        val raw = repository(CommittedLayout.Source, store)

        val rawPurposesBefore = purposes.size
        val raw0 = render(raw, 0)
        val raw1 = render(raw, 1)
        val raw3 = render(raw, 3)
        assertEquals(List(3) { DocumentPdfPurpose.EDITOR }, purposes.drop(rawPurposesBefore))
        assertTrue("source layout built nothing", store.directory.list().isNullOrEmpty())

        val base0 = render(withLayout, 0)
        val base2 = render(withLayout, 2)
        assertTrue("display page 0 is source page 4", base0.sameAs(raw3))
        assertFalse("display page 0 is not source page 1", base0.sameAs(raw0))
        assertTrue("source page 2 portrait", raw1.width < raw1.height)
        assertTrue("display page 3 (source page 2 turned) is landscape", base2.width > base2.height)
        assertEquals(1, store.directory.list()!!.size)
    }

    private suspend fun render(repository: PdfSigningRepository, page: Int): Bitmap {
        val preview = requireNotNull(repository.renderPage(DOCUMENT_ID, page, 600)) { "no preview for page $page" }
        return requireNotNull(BitmapFactory.decodeByteArray(preview.pngBytes, 0, preview.pngBytes.size))
    }

    private fun repository(committed: CommittedLayout, store: EditingBaseStore) = PdfSigningRepository(
        DerivedEditingBaseProvider(
            pdfAccess = SourceAccess(),
            layouts = { committed },
            writer = PageLayoutEditingBaseWriter(
                PageLayoutPdfWriter(
                    PdfBoxInitializer(context, logger),
                    OverlaySigningStrategy(PdfBoxInitializer(context, logger), dispatchers),
                    dispatchers
                )
            ),
            store = store,
            privacyLogger = logger,
            dispatchers = dispatchers
        ),
        UnsupportedTextRecognizer,
        logger,
        dispatchers
    )

    private inner class SourceAccess : DocumentPdfAccess {
        override suspend fun <T> withPdf(documentId: Long, purpose: DocumentPdfPurpose, block: suspend (File) -> T): DocumentPdfReadResult<T> {
            purposes += purpose
            return DocumentPdfReadResult.Read(block(source))
        }
        override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = throw UnsupportedOperationException()
        override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose): SelectedDocumentPdf? = throw UnsupportedOperationException()
        override suspend fun revisionSnapshot(documentId: Long): DocumentRevisionSnapshot? = throw UnsupportedOperationException()
    }

    private companion object {
        const val DOCUMENT_ID = 7L
    }
}
