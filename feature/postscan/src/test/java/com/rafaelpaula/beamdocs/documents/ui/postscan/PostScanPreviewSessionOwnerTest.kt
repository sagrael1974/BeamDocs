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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The staged preview session, at the level where the descriptor lives. The bitmap path cannot be
 * exercised here - `Bitmap` is a stubbed platform class on the JVM - so these tests pin the
 * lifecycle instead: what gets opened, at which width, when it is closed, and what a failure does.
 */
class PostScanPreviewSessionOwnerTest {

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

    /**
     * Setting `visiblePage` does not move a pager that has already composed. It composes before the
     * file is open, reads its initial page once, and then reports its own page back - so an opened
     * page that is not also *requested* is overwritten with page one the moment the surface speaks.
     */
    @Test
    fun `opening at a page asks the surface to scroll there, while opening and once open`() = runTest {
        val session = FakeSession(pageCount = 5)
        val owner = owner(FakeGateway(session))

        owner.openHeld(STAGED_PATH, pageCount = 5, initialPage = 2)

        val whileOpening = owner.uiState.value
        assertTrue(whileOpening.isSessionOpening)
        assertEquals(2, whileOpening.pageScrollRequest?.pageIndex)

        advanceUntilIdle()

        val open = owner.uiState.value
        assertEquals(2, open.visiblePage)
        assertEquals(2, open.pageScrollRequest?.pageIndex)
        // A new id, or the surface treats it as the request it has already handled and stays put.
        assertNotEquals(whileOpening.pageScrollRequest?.id, open.pageScrollRequest?.id)
    }

    /**
     * The surface reports a page only after it has acted on the request, so the report spends it. A
     * request left standing sends every pager composed later - a rotation - back to the opening
     * page, over the page the user moved to (P4-AC3).
     */
    @Test
    fun `a reported page spends the scroll request`() = runTest {
        val owner = owner(FakeGateway(FakeSession(pageCount = 3)))
        owner.openHeld(STAGED_PATH, pageCount = 3, initialPage = 0)
        advanceUntilIdle()

        owner.onVisiblePageChanged(1, POST_SCAN_PREVIEW_RENDER_WIDTH)
        advanceUntilIdle()

        assertEquals(1, owner.uiState.value.visiblePage)
        assertNull(owner.uiState.value.pageScrollRequest)
    }

    /** The row's page count can be wrong; the file's is not, and the pager follows the file. */
    @Test
    fun `a page beyond the file is requested at the file's last page`() = runTest {
        val owner = owner(FakeGateway(FakeSession(pageCount = 2)))

        owner.openHeld(STAGED_PATH, pageCount = 9, initialPage = 7)
        advanceUntilIdle()

        assertEquals(1, owner.uiState.value.visiblePage)
        assertEquals(1, owner.uiState.value.pageScrollRequest?.pageIndex)
    }

    /** The layout may ask for less than the policy width; it may never ask for more. */
    @Test
    fun `a page never renders above the policy width`() = runTest {
        val session = FakeSession(pageCount = 3)
        val owner = owner(FakeGateway(session))

        owner.openHeld(STAGED_PATH, pageCount = 3, initialPage = 0)
        session.completeAllRenders()
        advanceUntilIdle()
        owner.onVisiblePageChanged(1, targetWidthPx = 2_000)
        session.completeAllRenders()
        advanceUntilIdle()

        assertEquals(POST_SCAN_PREVIEW_RENDER_WIDTH, session.renderRequests.last().second)
    }

    /**
     * The ordering the finalize seam depends on. `PdfRenderer.Page.render` has no suspension point,
     * so a cancelled render finishes anyway - the fake reproduces that with `NonCancellable`. If
     * `release` only cancelled, the descriptor would close underneath a running render.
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

        session.completeAllRenders()
        advanceUntilIdle()

        assertTrue(release.isCompleted)
        assertTrue(session.closed)
        assertFalse(session.closedMidRender)
    }

    /**
     * The one a single `renderJob` could not survive: a second render supersedes the first, but the
     * first is still inside its uninterruptible body. The newcomer is waiting on the session's own
     * mutex, so *it* dies the instant it is cancelled - and joining only the newest job would let
     * the descriptor close on top of the render that is genuinely still running.
     */
    @Test
    fun `release waits for a superseded render, not just the newest one`() = runTest {
        val session = FakeSession(pageCount = 2)
        val owner = owner(FakeGateway(session))
        owner.openHeld(STAGED_PATH, pageCount = 2, initialPage = 0)
        advanceUntilIdle()
        owner.onVisiblePageChanged(1, POST_SCAN_PREVIEW_RENDER_WIDTH)
        advanceUntilIdle()
        assertEquals(1, session.rendersInFlight)

        val release = launch { owner.release() }
        advanceUntilIdle()
        assertFalse("closed while the superseded render was still running", session.closed)

        session.completeAllRenders()
        advanceUntilIdle()

        assertTrue(release.isCompleted)
        assertTrue(session.closed)
        assertFalse(session.closedMidRender)
    }

    /** Leaving the screen is not a reason to close a descriptor under a running render either. */
    @Test
    fun `close waits for the in-flight render before closing`() = runTest {
        val session = FakeSession(pageCount = 2)
        val owner = owner(FakeGateway(session))
        owner.openHeld(STAGED_PATH, pageCount = 2, initialPage = 0)
        advanceUntilIdle()

        owner.close()
        advanceUntilIdle()
        assertFalse("closed while a render was still running", session.closed)

        session.completeAllRenders()
        advanceUntilIdle()

        assertTrue(session.closed)
        assertFalse(session.closedMidRender)
    }

    /** A new source is a descriptor handover, and gets the same drain a release does. */
    @Test
    fun `reopening over a new source drains the previous session first`() = runTest {
        val first = FakeSession(pageCount = 2)
        val second = FakeSession(pageCount = 2)
        val gateway = FakeGateway(first, second)
        val owner = owner(gateway)
        owner.openHeld(STAGED_PATH, pageCount = 2, initialPage = 0)
        advanceUntilIdle()

        val reopen = launch { owner.openHeld(OTHER_PATH, pageCount = 2, initialPage = 0) }
        advanceUntilIdle()
        assertFalse("closed while a render was still running", first.closed)
        assertEquals(listOf(STAGED_PATH), gateway.opened.map { it.first })

        first.completeAllRenders()
        advanceUntilIdle()

        assertTrue(reopen.isCompleted)
        assertTrue(first.closed)
        assertFalse(first.closedMidRender)
        assertEquals(listOf(STAGED_PATH, OTHER_PATH), gateway.opened.map { it.first })
    }

    @Test
    fun `release is idempotent and clears the surface`() = runTest {
        val session = FakeSession(pageCount = 2)
        val owner = owner(FakeGateway(session))
        owner.openHeld(STAGED_PATH, pageCount = 2, initialPage = 0)
        session.completeAllRenders()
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
        session.completeAllRenders()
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
        val gateway = FakeGateway(openError = PdfViewerSessionError.SOURCE_UNAVAILABLE)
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
        session.completeAllRenders()
        advanceUntilIdle()
        assertEquals(
            PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED),
            owner.uiState.value.slots[0]
        )

        owner.retryPage(0, POST_SCAN_PREVIEW_RENDER_WIDTH)
        session.completeAllRenders()
        advanceUntilIdle()

        assertEquals(listOf(0, 0), session.renderRequests.map { it.first })
    }

    /**
     * Without a session there is nothing to render on, and reopening the staged file is not this
     * object's call - only the caller knows whether the source may still be read at all. The view
     * model owns that retry.
     */
    @Test
    fun `retry does nothing once the one-shot session has closed itself`() = runTest {
        val session = FakeSession(pageCount = 1)
        val gateway = FakeGateway(session)
        val owner = owner(gateway)
        owner.renderFirstPageOnce(STAGED_PATH, pageCount = 1)
        session.completeAllRenders()
        advanceUntilIdle()

        owner.retryPage(0, POST_SCAN_PREVIEW_RENDER_WIDTH)
        advanceUntilIdle()

        assertEquals(1, gateway.opened.size)
        assertEquals(1, session.renderRequests.size)
        assertFalse(owner.isOpen)
    }

    /** The narrow read: one page, then the descriptor goes, without anyone asking for it. */
    @Test
    fun `a one-shot render closes its own session`() = runTest {
        val session = FakeSession(pageCount = 4)
        val owner = owner(FakeGateway(session))

        owner.renderFirstPageOnce(STAGED_PATH, pageCount = 4)
        session.completeAllRenders()
        advanceUntilIdle()

        assertEquals(listOf(0 to POST_SCAN_PREVIEW_RENDER_WIDTH), session.renderRequests)
        assertEquals(1, session.closeCount)
        assertFalse(owner.isOpen)
    }

    private fun TestScope.owner(gateway: FakeGateway): PostScanPreviewSessionOwner {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return PostScanPreviewSessionOwner(
            gateway = gateway,
            dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
        )
    }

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

    /**
     * Renders are serialized behind a mutex and their bodies are uninterruptible, exactly as the
     * real session's are. Both halves matter: the mutex is where a superseded render dies the
     * moment it is cancelled, and the uninterruptible body is what the drain has to outlive.
     */
    private class FakeSession(override val pageCount: Int) : PdfViewerSession {
        val renderRequests = mutableListOf<Pair<Int, Int>>()
        var closeCount = 0
            private set
        var closedMidRender = false
            private set
        var rendersInFlight = 0
            private set
        var nextResult: PdfViewerPageRenderResult =
            PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)

        val closed: Boolean get() = closeCount > 0

        private val renderMutex = Mutex()
        private val gates = mutableListOf<CompletableDeferred<Unit>>()
        private var rendersRunFreely = false

        /**
         * Lets every render through - the ones already waiting and the ones still to come. The
         * second half matters because the entry points are suspending now: a test that calls this
         * before advancing the scheduler has not started its render yet.
         */
        fun completeAllRenders() {
            rendersRunFreely = true
            gates.forEach { it.complete(Unit) }
        }

        override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult {
            renderRequests += pageIndex to targetWidthPx
            return renderMutex.withLock {
                val gate = CompletableDeferred<Unit>().also { gates += it }
                if (rendersRunFreely) gate.complete(Unit)
                rendersInFlight += 1
                withContext(NonCancellable) { gate.await() }
                rendersInFlight -= 1
                nextResult
            }
        }

        override fun close() {
            if (rendersInFlight > 0) closedMidRender = true
            closeCount += 1
        }
    }

    private companion object {
        const val STAGED_PATH = "staged/session-1.pdf"
        const val OTHER_PATH = "staged/session-2.pdf"
    }
}
