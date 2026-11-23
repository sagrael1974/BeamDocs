package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

class PdfViewerSessionManagerTest {

    @Test
    fun `missing readable pdf returns source unavailable`() = runBlocking {
        val manager = delegate(store = FakeSecureDocumentStore(readableFile = null))

        val result = manager.withSession("secure-ref") { error("Session should not open") }

        assertEquals(
            PdfViewerSessionResult.Error(PdfViewerSessionError.SOURCE_UNAVAILABLE),
            result
        )
    }

    @Test
    fun `zero page pdf closes renderer and returns empty document`() = runBlocking {
        val renderer = FakeRenderer(pageCount = 0)
        val manager = delegate(renderer = renderer)

        val result = manager.withSession("secure-ref") { error("Session should not open") }

        assertEquals(
            PdfViewerSessionResult.Error(PdfViewerSessionError.EMPTY_DOCUMENT),
            result
        )
        assertTrue(renderer.closed)
    }

    @Test
    fun `session exposes page count without raw readable path`() = runBlocking {
        val manager = delegate(renderer = FakeRenderer(pageCount = 3))

        val result = manager.withSession("secure-ref") { session ->
            session.pageCount
        }

        assertEquals(PdfViewerSessionResult.Success(3), result)
    }

    @Test
    fun `open session forwards readable pdf purpose`() = runBlocking {
        val store = FakeSecureDocumentStore()
        val manager = delegate(store = store, renderer = FakeRenderer(pageCount = 1))

        manager.openSession("secure-ref", ReadablePdfPurpose.POST_SCAN_PREVIEW)

        assertEquals(listOf(ReadablePdfPurpose.POST_SCAN_PREVIEW), store.openScopePurposes)
    }

    @Test
    fun `open session defaults to viewer session purpose`() = runBlocking {
        val store = FakeSecureDocumentStore()
        val manager = delegate(store = store, renderer = FakeRenderer(pageCount = 1))

        manager.openSession("secure-ref")

        assertEquals(listOf(ReadablePdfPurpose.VIEWER_SESSION), store.openScopePurposes)
    }

    @Test
    fun `out of range page returns page error`() = runBlocking {
        val manager = delegate(renderer = FakeRenderer(pageCount = 1))

        val result = manager.withSession("secure-ref") { session ->
            session.renderPage(pageIndex = 1, targetWidthPx = 100)
        }

        assertEquals(
            PdfViewerSessionResult.Success(
                PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.PAGE_OUT_OF_RANGE)
            ),
            result
        )
    }

    @Test
    fun `render failure closes opened page`() = runBlocking {
        val page = FakePage()
        val manager = delegate(
            renderer = FakeRenderer(pageCount = 1, pages = mutableListOf(page)),
            bitmapRenderer = ThrowingBitmapRenderer()
        )

        val result = manager.withSession("secure-ref") { session ->
            session.renderPage(pageIndex = 0, targetWidthPx = 100)
        }

        assertEquals(
            PdfViewerSessionResult.Success(
                PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)
            ),
            result
        )
        assertTrue(page.closed)
    }

    @Test
    fun `render operations are serialized per session`() = runBlocking {
        val renderer = FakeRenderer(
            pageCount = 2,
            pages = mutableListOf(FakePage(), FakePage())
        )
        val bitmapRenderer = BlockingThrowingBitmapRenderer()
        val manager = delegate(renderer = renderer, bitmapRenderer = bitmapRenderer)

        manager.withSession("secure-ref") { session ->
            coroutineScope {
                val first = async(Dispatchers.Default) { session.renderPage(0, 100) }
                val second = async(Dispatchers.Default) { session.renderPage(1, 100) }
                first.await()
                second.await()
            }
        }

        assertEquals(1, bitmapRenderer.maxActiveRenders.get())
        assertTrue(renderer.openedPages.all { it.closed })
    }

    @Test
    fun `render size uses viewer processing cap`() {
        val size = PdfProcessingPolicy.calculateViewerRenderSize(
            pageWidth = 1,
            pageHeight = 20_000,
            targetWidth = 2_000
        )

        assertTrue(size.width.toLong() * size.height.toLong() <= PdfProcessingPolicy.MAX_VIEWER_RENDER_PIXELS)
        assertTrue(size.width >= 1)
        assertTrue(size.height >= 1)
    }

    @Test
    fun `session closes renderer after successful block`() = runBlocking {
        val renderer = FakeRenderer(pageCount = 1)
        val manager = delegate(renderer = renderer)

        val result = manager.withSession("secure-ref") { "done" }

        assertEquals(PdfViewerSessionResult.Success("done"), result)
        assertTrue(renderer.closed)
    }

    private fun delegate(
        store: FakeSecureDocumentStore = FakeSecureDocumentStore(),
        renderer: FakeRenderer = FakeRenderer(pageCount = 1),
        bitmapRenderer: PdfViewerBitmapRenderer = ThrowingBitmapRenderer()
    ): PdfViewerSessionManagerDelegate =
        PdfViewerSessionManagerDelegate(
            documentStore = store,
            rendererFactory = FakeRendererFactory(renderer),
            bitmapRenderer = bitmapRenderer,
            ioDispatcher = Dispatchers.Unconfined,
            rendererDispatcher = Dispatchers.Unconfined
        )
}

private class FakeSecureDocumentStore(
    private val readableFile: File? = Files.createTempFile("beamdocs-viewer", ".pdf").toFile()
) : SecureDocumentStore {
    override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
        error("text artifact call on a PDF-only test double")

    override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

    override fun deleteTextArtifact(ref: String?) {
        error("text artifact call on a PDF-only test double")
    }

    val openScopePurposes = mutableListOf<ReadablePdfPurpose>()

    override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
    override fun securePdf(plainPdfPath: String): String? = plainPdfPath

    override fun <T> withReadablePdf(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: (File) -> T
    ): T? = readableFile?.let(block)

    override suspend fun <T> withReadablePdfSuspending(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): T? = readableFile?.let { block(it) }

    override fun openReadablePdfScope(
        pdfPath: String,
        purpose: ReadablePdfPurpose
    ): ReadablePdfScope? {
        openScopePurposes += purpose
        return readableFile?.let { ReadablePdfScope(it) }
    }

    override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
    override fun isSecurePath(path: String): Boolean = true
    override fun exists(path: String): Boolean = readableFile != null
    override fun validatePdf(pdfPath: String): PdfValidationResult = PdfValidationResult.Valid(
        pageCount = 1,
        sizeBytes = 1L
    )
    override fun generateThumbnail(pdfPath: String): String? = null
    override fun renamePdf(currentPath: String, newName: String): String? = currentPath
    override fun createDocumentFile(fileName: String): File = Files.createTempFile(fileName, ".pdf").toFile()
    override fun deleteArtifact(path: String): Boolean = true
}

private class FakeRendererFactory(
    private val renderer: FakeRenderer
) : PdfViewerRendererFactory {
    override fun open(pdfFile: File): PdfViewerRenderer = renderer
}

private class FakeRenderer(
    override val pageCount: Int,
    private val pages: MutableList<FakePage> = mutableListOf(FakePage())
) : PdfViewerRenderer {
    val openedPages = mutableListOf<FakePage>()
    var closed = false

    override fun openPage(pageIndex: Int): PdfViewerPage {
        val page = pages.removeAt(0)
        openedPages += page
        return page
    }

    override fun close() {
        closed = true
    }
}

private class FakePage : PdfViewerPage {
    override val width: Int = 600
    override val height: Int = 800
    var closed = false

    override fun render(bitmap: android.graphics.Bitmap) = Unit

    override fun close() {
        closed = true
    }
}

private class ThrowingBitmapRenderer : PdfViewerBitmapRenderer {
    override fun render(page: PdfViewerPage, width: Int, height: Int): android.graphics.Bitmap {
        throw IllegalStateException("test render failure")
    }
}

private class BlockingThrowingBitmapRenderer : PdfViewerBitmapRenderer {
    val maxActiveRenders = AtomicInteger(0)
    private val activeRenders = AtomicInteger(0)

    override fun render(page: PdfViewerPage, width: Int, height: Int): android.graphics.Bitmap {
        val active = activeRenders.incrementAndGet()
        updateMax(active)
        Thread.sleep(20)
        activeRenders.decrementAndGet()
        throw IllegalStateException("test render failure")
    }

    private fun updateMax(active: Int) {
        while (true) {
            val current = maxActiveRenders.get()
            if (active <= current || maxActiveRenders.compareAndSet(current, active)) return
        }
    }
}
