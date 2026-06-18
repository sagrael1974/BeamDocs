package com.rafaelpaula.beamdocs.core.file

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfPageRepositoryTest {

    @Test
    fun `same document open reuses existing session`() = runBlocking {
        val gateway = FakeSessionGateway()
        val repository = delegate(gateway)

        val first = repository.openDocument(documentId = 7L, pdfPath = "secure-ref")
        val second = repository.openDocument(documentId = 7L, pdfPath = "secure-ref")

        assertEquals(PdfPageOpenResult.Success(pageCount = 4, reusedSession = false), first)
        assertEquals(PdfPageOpenResult.Success(pageCount = 4, reusedSession = true), second)
        assertEquals(1, gateway.openCount)
        assertFalse(gateway.sessions.single().closed)
        repository.close()
    }

    @Test
    fun `opening different document closes previous session`() = runBlocking {
        val gateway = FakeSessionGateway()
        val repository = delegate(gateway)

        repository.openDocument(documentId = 1L, pdfPath = "first")
        val firstSession = gateway.sessions.single()
        repository.openDocument(documentId = 2L, pdfPath = "second")

        assertTrue(firstSession.closed)
        assertEquals(2, gateway.openCount)
        repository.close()
    }

    @Test
    fun `render without open session returns safe session error`() = runBlocking {
        val repository = delegate(FakeSessionGateway())

        val result = repository.renderPage(
            documentId = 1L,
            pageIndex = 0,
            targetWidthPx = 1_000,
            priority = PdfPageRenderPriority.VISIBLE
        )

        assertEquals(PdfPageResult.SessionError(PdfViewerSessionError.SOURCE_UNAVAILABLE), result)
        repository.close()
    }

    @Test
    fun `render job queue returns visible work before preload work`() = runBlocking {
        val queue = PdfRenderJobQueue()
        val preload = PdfRenderJob(
            pageIndex = 2,
            targetWidthPx = 1_000,
            priority = PdfPageRenderPriority.DELAYED_PRELOAD,
            result = CompletableDeferred()
        )
        val visible = PdfRenderJob(
            pageIndex = 0,
            targetWidthPx = 1_000,
            priority = PdfPageRenderPriority.VISIBLE,
            result = CompletableDeferred()
        )

        queue.enqueue(preload)
        queue.enqueue(visible)

        assertSame(visible.result, queue.take()?.result)
        assertSame(preload.result, queue.take()?.result)
        queue.close(PdfViewerPageRenderError.SESSION_CLOSED)
    }

    @Test
    fun `lru cache evicts least recently used page`() {
        val cache = PdfViewerLruCache<Int, String>(maxEntries = 3)

        cache[0] = "zero"
        cache[1] = "one"
        cache[2] = "two"
        cache[0]
        cache[3] = "three"

        assertEquals(listOf(2, 0, 3), cache.keys())
        assertFalse(cache.containsKey(1))
        assertTrue(cache.containsKey(0))
    }

    @Test
    fun `prefetch renders two pages on either side within document bounds`() = runBlocking {
        val gateway = FakeSessionGateway()
        val repository = delegate(gateway)

        repository.openDocument(documentId = 7L, pdfPath = "secure-ref")
        repository.prefetchAdjacent(documentId = 7L, visiblePageIndex = 2, targetWidthPx = 1_000)

        assertEquals(listOf(0, 1, 3), gateway.sessions.single().renderCalls.map { it.pageIndex })
        repository.close()
    }

    private fun delegate(gateway: PdfViewerSessionGateway): PdfPageRepositoryDelegate =
        PdfPageRepositoryDelegate(
            sessionManager = gateway,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            dispatcher = Dispatchers.Unconfined
        )
}

private class FakeSessionGateway : PdfViewerSessionGateway {
    val sessions = mutableListOf<FakePdfViewerSession>()
    var openCount = 0

    override suspend fun openSession(pdfPath: String): PdfViewerSessionOpenResult {
        openCount += 1
        return FakePdfViewerSession(pageCount = 4)
            .also { sessions += it }
            .let(PdfViewerSessionOpenResult::Success)
    }
}

private class FakePdfViewerSession(
    override val pageCount: Int
) : PdfViewerSession {
    var closed = false
    val renderCalls = mutableListOf<FakeRenderCall>()

    override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult {
        renderCalls += FakeRenderCall(pageIndex, targetWidthPx)
        return PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)
    }

    override fun close() {
        closed = true
    }
}

private data class FakeRenderCall(
    val pageIndex: Int,
    val targetWidthPx: Int
)
