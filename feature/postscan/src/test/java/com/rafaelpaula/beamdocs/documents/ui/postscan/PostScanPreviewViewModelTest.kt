package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerSession
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionGateway
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionOpenResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The finished review's preview, at the level where the file is opened.
 *
 * A successful render cannot be produced here - it would have to hand back a `Bitmap`, which is a
 * stubbed platform class on the JVM - so the fake session always fails its render. That is enough
 * for what these tests are about: which file is opened, at which page, and how many times.
 */
class PostScanPreviewViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `opens the saved document at the page the review was handed`() = runTest(dispatcher) {
        // One session per attempt: the fake's render always fails, so all three are used, and the
        // page has to survive every one of them.
        val gateway = FakeGateway(
            FakeSession(pageCount = 5),
            FakeSession(pageCount = 5),
            FakeSession(pageCount = 5)
        )
        val viewModel = viewModel(gateway)

        viewModel.openDocument(DOCUMENT_PATH, pageCount = 5, initialPage = 2)
        advanceUntilIdle()

        assertEquals(DOCUMENT_PATH to ReadablePdfPurpose.POST_SCAN_PREVIEW, gateway.opened.first())
        assertEquals(2, viewModel.uiState.value.visiblePage)
    }

    @Test
    fun `it renders the handed page, not page one`() = runTest(dispatcher) {
        val session = FakeSession(pageCount = 5)
        val viewModel = viewModel(FakeGateway(session))

        viewModel.openDocument(DOCUMENT_PATH, pageCount = 5, initialPage = 2)
        advanceUntilIdle()

        assertEquals(2 to POST_SCAN_PREVIEW_RENDER_WIDTH, session.renderRequests.first())
    }

    /** No path is not a failed read, so it is not retried either. */
    @Test
    fun `a missing path shows the source as unavailable without opening anything`() = runTest(dispatcher) {
        val gateway = FakeGateway()
        val viewModel = viewModel(gateway)

        viewModel.openDocument(null, pageCount = 1, initialPage = 0)
        advanceUntilIdle()

        assertTrue(gateway.opened.isEmpty())
        assertEquals(
            PdfViewerSessionError.SOURCE_UNAVAILABLE,
            viewModel.uiState.value.viewerError
        )
    }

    /**
     * F11, moved out of Compose and otherwise unchanged: an imported file may still be landing when
     * the review opens, so a failure is tried three times in all and then left alone.
     */
    @Test
    fun `a failing attempt is retried up to the cap and no further`() = runTest(dispatcher) {
        val gateway = FakeGateway(openError = PdfViewerSessionError.OPEN_FAILED)
        val viewModel = viewModel(gateway)

        viewModel.openDocument(DOCUMENT_PATH, pageCount = 1, initialPage = 0)
        advanceUntilIdle()

        assertEquals(POST_SCAN_PREVIEW_MAX_ATTEMPTS, gateway.opened.size)
    }

    /** The same document twice is the screen recomposing, not a reason to start over. */
    @Test
    fun `reopening the same document does nothing`() = runTest(dispatcher) {
        val gateway = FakeGateway(openError = PdfViewerSessionError.OPEN_FAILED)
        val viewModel = viewModel(gateway)

        viewModel.openDocument(DOCUMENT_PATH, pageCount = 3, initialPage = 1)
        advanceUntilIdle()
        val afterFirst = gateway.opened.size

        viewModel.openDocument(DOCUMENT_PATH, pageCount = 3, initialPage = 0)
        advanceUntilIdle()

        assertEquals(afterFirst, gateway.opened.size)
    }

    private fun viewModel(gateway: FakeGateway): PostScanPreviewViewModel =
        PostScanPreviewViewModel(
            PostScanPreviewSessionOwner(
                gateway = gateway,
                dispatchers = CoroutineDispatchers(
                    main = dispatcher,
                    io = dispatcher,
                    default = dispatcher
                )
            )
        )

    private class FakeGateway(
        vararg sessions: FakeSession,
        private val openError: PdfViewerSessionError? = null
    ) : PdfViewerSessionGateway {
        val opened = mutableListOf<Pair<String, ReadablePdfPurpose>>()
        private val queue = ArrayDeque(sessions.toList())

        override suspend fun openSession(
            pdfPath: String,
            purpose: ReadablePdfPurpose
        ): PdfViewerSessionOpenResult {
            opened += pdfPath to purpose
            val session = queue.removeFirstOrNull()
                ?: return PdfViewerSessionOpenResult.Error(
                    openError ?: PdfViewerSessionError.OPEN_FAILED
                )
            return PdfViewerSessionOpenResult.Success(session)
        }
    }

    private class FakeSession(override val pageCount: Int) : PdfViewerSession {
        val renderRequests = mutableListOf<Pair<Int, Int>>()

        override suspend fun renderPage(
            pageIndex: Int,
            targetWidthPx: Int
        ): PdfViewerPageRenderResult {
            renderRequests += pageIndex to targetWidthPx
            return PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)
        }

        override fun close() = Unit
    }

    private companion object {
        const val DOCUMENT_PATH = "documents/saved-1.pdf"
    }
}
