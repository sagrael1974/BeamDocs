package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerSession
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionGateway
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionOpenResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The staged preview session, at the level where the descriptor lives. The bitmap path cannot be
 * exercised here - `Bitmap` is a stubbed platform class on the JVM - so these tests pin the
 * lifecycle instead: what gets opened, at which width, when it is closed, and what a failure does.
 */
class StagedPdfPreviewSessionOwnerTest {

    @Test
    fun `a held session renders its first page at the policy width`() = runTest {
        val session = FakeSession(pageCount = 3)
        val gateway = FakeGateway(session)
        val owner = owner(gateway)

        owner.openHeld(STAGED_PATH, pageCount = 3, initialPage = 0)
        advanceUntilIdle()

        assertEquals(listOf(STAGED_PATH to ReadablePdfPurpose.POST_SCAN_PREVIEW), gateway.opened)
        assertEquals(listOf(0 to POST_SCAN_PREVIEW_RENDER_WIDTH), session.renderRequests)
        assertEquals(3, owner.uiState.value.pageCount)
        assertFalse(owner.uiState.value.isSessionOpening)
        assertFalse(session.closed)
    }

    /** The layout may ask for less than the policy width; it may never ask for more. */
    @Test
    fun `a page never renders above the policy width`() = runTest {
        val session = FakeSession(pageCount = 3)
        val owner = owner(FakeGateway(session))

        owner.openHeld(STAGED_PATH, pageCount = 3, initialPage = 0)
        session.completeRender()
        advanceUntilIdle()
        owner.onVisiblePageChanged(1, targetWidthPx = 2_000)
        session.completeRender()
        advanceUntilIdle()

        assertEquals(POST_SCAN_PREVIEW_RENDER_WIDTH, session.renderRequests.last().second)
    }

    /**
     * The ordering the finalize seam depends on. `PdfRenderer.Page.render` has no suspension point,
     * so a cancelled render finishes anyway - the fake reproduces that with `NonCancellable`. If
     * `release` only cancelled, the descriptor would close underneath a running render; joining is
     * what makes the guarantee real.
     */
    @Test
    fun `release closes only after the in-flight render has finished`() = runTest {
        val session = FakeSession(pageCount = 2)
        val owner = owner(FakeGateway(session))
        owner.openHeld(STAGED_PATH, pageCount = 2, initialPage = 0)
        advanceUntilIdle()

        val release = launch { owner.release() }
        advanceUntilIdle()
        assertFalse("closed while a render was still running", session.closed)

        session.completeRender()
        advanceUntilIdle()

        assertTrue(release.isCompleted)
        assertTrue(session.closed)
        assertFalse(session.closedMidRender)
    }

    @Test
    fun `release is idempotent and clears the surface`() = runTest {
        val session = FakeSession(pageCount = 2)
        val owner = owner(FakeGateway(session))
        owner.openHeld(STAGED_PATH, pageCount = 2, initialPage = 0)
        session.completeRender()
        advanceUntilIdle()

        owner.release()
        owner.release()
        advanceUntilIdle()

        assertEquals(1, session.closeCount)
        assertFalse(owner.isOpen)
        assertEquals(0, owner.uiState.value.pageCount)
        assertNull(owner.uiState.value.viewerError)
    }

    /** A closed owner is finished. Release is not: a failed finalization is reviewable again. */
    @Test
    fun `a closed owner opens nothing`() = runTest {
        val gateway = FakeGateway(FakeSession(pageCount = 1))
        val owner = owner(gateway)

        owner.close()
        owner.openHeld(STAGED_PATH, pageCount = 1, initialPage = 0)
        owner.renderFirstPageOnce(STAGED_PATH, pageCount = 1)
        advanceUntilIdle()

        assertTrue(gateway.opened.isEmpty())
    }

    @Test
    fun `a released owner can be opened again`() = runTest {
        val gateway = FakeGateway(FakeSession(pageCount = 1))
        val owner = owner(gateway)

        owner.release()
        owner.openHeld(STAGED_PATH, pageCount = 1, initialPage = 0)
        advanceUntilIdle()

        assertEquals(1, gateway.opened.size)
    }

    /**
     * What keeps the surface from blinking when finalization takes the file: the descriptor goes,
     * the page the user is looking at stays.
     */
    @Test
    fun `releasing with the pages kept leaves the surface intact`() = runTest {
        val session = FakeSession(pageCount = 2)
        val owner = owner(FakeGateway(session))
        owner.openHeld(STAGED_PATH, pageCount = 2, initialPage = 0)
        session.completeRender()
        advanceUntilIdle()

        owner.release(keepRenderedPages = true)
        advanceUntilIdle()

        assertEquals(2, owner.uiState.value.pageCount)
        assertFalse(owner.uiState.value.isSessionOpening)
        assertFalse(owner.isOpen)
        assertEquals(1, session.closeCount)
    }

    @Test
    fun `an open failure surfaces as a viewer error`() = runTest {
        val gateway = FakeGateway(session = null, openError = PdfViewerSessionError.SOURCE_UNAVAILABLE)
        val owner = owner(gateway)

        owner.openHeld(STAGED_PATH, pageCount = 1, initialPage = 0)
        advanceUntilIdle()

        assertEquals(PdfViewerSessionError.SOURCE_UNAVAILABLE, owner.uiState.value.viewerError)
        assertFalse(owner.uiState.value.isSessionOpening)
    }

    @Test
    fun `a failed page can be retried on the open session`() = runTest {
        val session = FakeSession(pageCount = 2)
        val owner = owner(FakeGateway(session))
        owner.openHeld(STAGED_PATH, pageCount = 2, initialPage = 0)
        session.nextResult = PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)
        session.completeRender()
        advanceUntilIdle()
        assertEquals(
            PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED),
            owner.uiState.value.slots[0]
        )

        owner.retryPage(0, POST_SCAN_PREVIEW_RENDER_WIDTH)
        advanceUntilIdle()

        assertEquals(listOf(0, 0), session.renderRequests.map { it.first })
    }

    /** The narrow read: one page, then the descriptor goes, without anyone asking for it. */
    @Test
    fun `a one-shot render closes its own session`() = runTest {
        val session = FakeSession(pageCount = 4)
        val owner = owner(FakeGateway(session))

        owner.renderFirstPageOnce(STAGED_PATH, pageCount = 4)
        session.completeRender()
        advanceUntilIdle()

        assertEquals(listOf(0 to POST_SCAN_PREVIEW_RENDER_WIDTH), session.renderRequests)
        assertEquals(1, session.closeCount)
        assertFalse(owner.isOpen)
    }

    private fun kotlinx.coroutines.test.TestScope.owner(gateway: FakeGateway): StagedPdfPreviewSessionOwner {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return StagedPdfPreviewSessionOwner(
            gateway = gateway,
            dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
        )
    }

    private class FakeGateway(
        private val session: FakeSession?,
        private val openError: PdfViewerSessionError = PdfViewerSessionError.OPEN_FAILED
    ) : PdfViewerSessionGateway {
        val opened = mutableListOf<Pair<String, ReadablePdfPurpose>>()

        override suspend fun openSession(
            pdfPath: String,
            purpose: ReadablePdfPurpose
        ): PdfViewerSessionOpenResult {
            opened += pdfPath to purpose
            return session
                ?.let(PdfViewerSessionOpenResult::Success)
                ?: PdfViewerSessionOpenResult.Error(openError)
        }
    }

    private class FakeSession(override val pageCount: Int) : PdfViewerSession {
        val renderRequests = mutableListOf<Pair<Int, Int>>()
        var closeCount = 0
            private set
        var closedMidRender = false
            private set
        var nextResult: PdfViewerPageRenderResult =
            PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)

        val closed: Boolean get() = closeCount > 0

        private var gate = CompletableDeferred<Unit>()
        private var rendering = false

        fun completeRender() {
            gate.complete(Unit)
            gate = CompletableDeferred<Unit>().apply { complete(Unit) }
        }

        override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult {
            renderRequests += pageIndex to targetWidthPx
            rendering = true
            // A real page render cannot be interrupted half way, so neither can this one.
            withContext(NonCancellable) { gate.await() }
            rendering = false
            return nextResult
        }

        override fun close() {
            if (rendering) closedMidRender = true
            closeCount += 1
        }
    }

    private companion object {
        const val STAGED_PATH = "staged/session-1.pdf"
    }
}
