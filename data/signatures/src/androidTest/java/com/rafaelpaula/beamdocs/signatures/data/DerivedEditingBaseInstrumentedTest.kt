package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EditingBaseStore
import com.rafaelpaula.beamdocs.core.file.usePage
import com.rafaelpaula.beamdocs.core.file.usePdfRenderer
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import com.rafaelpaula.beamdocs.documents.domain.repository.SelectedDocumentPdf
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Page tools R3a, AC2: the derived editing base shows exactly what a revision save with the same
 * layout and no elements writes, page by page, because both come from [PageLayoutPdfWriter]. The
 * fixture is synthetic, generated here and deleted afterwards.
 */
@RunWith(AndroidJUnit4::class)
class DerivedEditingBaseInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)
    private val logger = PrivacyLogger()
    private lateinit var directory: File
    private lateinit var fixtures: PageLayoutFixtures
    private lateinit var harness: RevisionSaveDeviceHarness
    private lateinit var store: EditingBaseStore
    private lateinit var source: File

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(context)
        directory = File(context.cacheDir, "editing-base-test").apply {
            deleteRecursively()
            mkdirs()
        }
        fixtures = PageLayoutFixtures(directory)
        harness = RevisionSaveDeviceHarness(context, File(directory, "harness"))
        store = EditingBaseStore { File(directory, EditingBaseStore.DIRECTORY) }
    }

    @After
    fun tearDown() {
        harness.cleanUp()
        directory.deleteRecursively()
    }

    @Test
    fun the_base_renders_page_for_page_like_the_saved_revision_of_the_same_layout() = runBlocking {
        source = fixtures.write(ProbePageKind.VECTOR, pageCount = PAGES, markedSource = 0)
        harness.open(source, PAGES)
        val saved = harness.save(LAYOUT, emptyList())
        assertTrue("the save with the layout must succeed: $saved", saved is RevisionSaveOutcome.Saved)
        val savedPdf = harness.published.single().pdf

        val base = File(requireNotNull(provider(LAYOUT).pdfPath(DOCUMENT_ID)))

        assertEquals(store.directory.canonicalFile, base.parentFile!!.canonicalFile)
        val expected = render(savedPdf)
        val actual = render(base)
        try {
            assertEquals(PAGES, expected.size)
            assertEquals(PAGES, actual.size)
            for (page in 0 until PAGES) {
                assertEquals("page $page size", expected[page].size, actual[page].size)
                assertTrue("page $page renders the same", expected[page].bitmap.sameAs(actual[page].bitmap))
            }
            // The rotated page is landscape; the moved first source page is displayed last.
            assertTrue(actual[ROTATED_DISPLAY].size.first > actual[ROTATED_DISPLAY].size.second)
            assertNotSamePages(render(source), actual)
        } finally {
            (expected + actual).forEach { it.bitmap.recycle() }
        }
    }

    /** AC10 on a device: the real writer refuses an encrypted source and leaves nothing behind. */
    @Test
    fun an_encrypted_source_gets_no_base_and_leaves_no_file() = runBlocking {
        source = fixtures.writeShaped(PDRectangle.A4, rotation = 0, encrypted = true, pageCount = 2)

        val turned = requireNotNull(PageLayout.of(listOf(1, 0), listOf(0, 90)))
        assertNull(provider(turned).pdfPath(DOCUMENT_ID))
        assertEquals(emptyList<String>(), store.directory.list()?.toList().orEmpty())
    }

    private fun provider(layout: PageLayout) = DerivedEditingBaseProvider(
        pdfAccess = SourceAccess(),
        layouts = { CommittedLayout.Applied(1, layout) },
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
    )

    private class RenderedPage(val size: Pair<Int, Int>, val bitmap: Bitmap)

    private fun render(pdf: File): List<RenderedPage> =
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).usePdfRenderer { renderer ->
                (0 until renderer.pageCount).map { index ->
                    renderer.openPage(index).usePage { page ->
                        val height = RENDER_WIDTH * page.height / page.width
                        val bitmap = Bitmap.createBitmap(RENDER_WIDTH, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        RenderedPage(page.width to page.height, bitmap)
                    }
                }
            }
        }

    /** Guards the comparison itself: the base is not simply the source in source order. */
    private fun assertNotSamePages(sourcePages: List<RenderedPage>, basePages: List<RenderedPage>) {
        try {
            val identical = sourcePages.indices.all { page ->
                sourcePages[page].size == basePages[page].size && sourcePages[page].bitmap.sameAs(basePages[page].bitmap)
            }
            assertTrue("the base must differ from the raw source", !identical)
        } finally {
            sourcePages.forEach { it.bitmap.recycle() }
        }
    }

    private inner class SourceAccess : DocumentPdfAccess {
        override suspend fun <T> withPdf(
            documentId: Long,
            purpose: DocumentPdfPurpose,
            block: suspend (File) -> T
        ): DocumentPdfReadResult<T> {
            assertEquals("the base is built from the raw source", DocumentPdfPurpose.EDITOR, purpose)
            return DocumentPdfReadResult.Read(block(source))
        }

        override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = unsupported()
        override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose): SelectedDocumentPdf? = unsupported()
        override suspend fun revisionSnapshot(documentId: Long): DocumentRevisionSnapshot? = unsupported()
    }

    private companion object {
        const val DOCUMENT_ID = RevisionSaveDeviceHarness.DOCUMENT_ID
        const val PAGES = 4
        const val RENDER_WIDTH = 600
        const val ROTATED_DISPLAY = 2

        /** Display order 4-1-2-3; source page 2 (index 1, displayed third) turned by 90 degrees. */
        val LAYOUT = requireNotNull(PageLayout.of(listOf(3, 0, 1, 2), listOf(0, 90, 0, 0)))

        fun unsupported(): Nothing = throw UnsupportedOperationException()
    }
}
