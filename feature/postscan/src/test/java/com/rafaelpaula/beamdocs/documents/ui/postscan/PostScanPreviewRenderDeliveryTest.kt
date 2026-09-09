package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerSession
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionGateway
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionOpenResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PostScanPreviewRenderDeliveryTest {
    @Test
    fun `a neighboring page request does not strand the visible page in loading`() = runTest {
        val main = StandardTestDispatcher(testScheduler, "main")
        val renderer = StandardTestDispatcher(testScheduler, "renderer")
        val session = DispatchingSession(renderer)
        val owner = PostScanPreviewSessionOwner(
            gateway(session), CoroutineDispatchers(main, renderer, renderer)
        )
        try {
            owner.openHeld("synthetic.pdf", pageCount = 5, initialPage = 0)
            advanceUntilIdle()
            owner.onPageNeedsRender(1, 720)
            advanceUntilIdle()
            session.finishFirstPage.complete(Unit)
            advanceUntilIdle()

            assertEquals(listOf(0, 1), session.finishedPages)
            assertEquals(0, owner.uiState.value.visiblePage)
            // Error results use the same delivery path as bitmaps without requiring Android.
            assertEquals(terminalSlot, owner.uiState.value.slots[0])
            assertEquals(terminalSlot, owner.uiState.value.slots[1])
        } finally {
            session.finishFirstPage.complete(Unit)
            owner.close()
            advanceUntilIdle()
        }
    }

    @Test
    fun `duplicate page requests share the render already in flight`() = runTest {
        val main = StandardTestDispatcher(testScheduler, "main")
        val renderer = StandardTestDispatcher(testScheduler, "renderer")
        val session = DispatchingSession(renderer)
        val owner = PostScanPreviewSessionOwner(
            gateway(session), CoroutineDispatchers(main, renderer, renderer)
        )
        try {
            owner.openHeld("synthetic.pdf", pageCount = 5, initialPage = 0)
            advanceUntilIdle()
            owner.onVisiblePageChanged(0, 720)
            owner.onPageNeedsRender(0, 720)
            advanceUntilIdle()
            session.finishFirstPage.complete(Unit)
            advanceUntilIdle()

            assertEquals(listOf(0), session.finishedPages)
            assertEquals(terminalSlot, owner.uiState.value.slots[0])
        } finally {
            session.finishFirstPage.complete(Unit)
            owner.close()
            advanceUntilIdle()
        }
    }

    private fun gateway(session: PdfViewerSession) = object : PdfViewerSessionGateway {
        override suspend fun openSession(
            pdfPath: String,
            purpose: ReadablePdfPurpose
        ): PdfViewerSessionOpenResult = PdfViewerSessionOpenResult.Success(session)
    }

    /** Models the real mutex AND dispatcher return, where cancellation can discard a result. */
    private class DispatchingSession(private val renderer: CoroutineDispatcher) : PdfViewerSession {
        override val pageCount = 5
        val finishFirstPage = CompletableDeferred<Unit>()
        val finishedPages = mutableListOf<Int>()
        private val mutex = Mutex()

        override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult =
            mutex.withLock {
                withContext(renderer) {
                    if (pageIndex == 0) withContext(NonCancellable) { finishFirstPage.await() }
                    finishedPages += pageIndex
                    PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)
                }
            }

        override fun close() = Unit
    }

    private companion object {
        val terminalSlot = PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED)
    }
}
