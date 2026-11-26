package com.rafaelpaula.beamdocs.core.file

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import java.io.File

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
    fun `same document with different pdf path opens a fresh session`() = runBlocking {
        val gateway = FakeSessionGateway()
        val repository = delegate(gateway)

        repository.openDocument(documentId = 7L, pdfPath = "first-secure-ref")
        val firstSession = gateway.sessions.single()
        val second = repository.openDocument(documentId = 7L, pdfPath = "second-secure-ref")

        assertTrue(firstSession.closed)
        assertEquals(PdfPageOpenResult.Success(pageCount = 4, reusedSession = false), second)
        assertEquals(2, gateway.openCount)
        repository.close()
    }

    @Test
    fun `closing old pdf path does not close fresh session for same document`() = runBlocking {
        val gateway = FakeSessionGateway()
        val repository = delegate(gateway)

        repository.openDocument(documentId = 7L, pdfPath = "first-secure-ref")
        val firstSession = gateway.sessions.single()
        repository.openDocument(documentId = 7L, pdfPath = "second-secure-ref")
        val secondSession = gateway.sessions.last()

        repository.closeDocument(documentId = 7L, pdfPath = "first-secure-ref")

        assertTrue(firstSession.closed)
        assertFalse(secondSession.closed)
        repository.close()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `closing active document is dispatched off caller context`() = runTest {
        val gateway = FakeSessionGateway()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repository = PdfPageRepositoryDelegate(
            sessionManager = gateway,
            scope = CoroutineScope(SupervisorJob() + dispatcher),
            ioDispatcher = dispatcher,
            rendererDispatcher = dispatcher
        )

        repository.openDocument(documentId = 7L, pdfPath = "secure-ref")
        val activeSession = gateway.sessions.single()

        val closeJob = async { repository.closeDocument(documentId = 7L) }

        assertFalse(activeSession.closed)
        assertFalse(closeJob.isCompleted)

        advanceUntilIdle()

        assertTrue(activeSession.closed)
        assertTrue(closeJob.isCompleted)
        repository.close()
    }

    @Test
    fun `post scan preview purpose is passed to session gateway`() = runBlocking {
        val gateway = FakeSessionGateway()
        val repository = delegate(gateway)

        repository.openDocument(
            documentId = 7L,
            pdfPath = "secure-ref",
            purpose = ReadablePdfPurpose.POST_SCAN_PREVIEW
        )

        assertEquals(listOf(ReadablePdfPurpose.POST_SCAN_PREVIEW), gateway.openPurposes)
        repository.close()
    }

    @Test
    fun `default document open uses viewer session purpose`() = runBlocking {
        val gateway = FakeSessionGateway()
        val repository = delegate(gateway)

        repository.openDocument(documentId = 7L, pdfPath = "secure-ref")

        assertEquals(listOf(ReadablePdfPurpose.VIEWER_SESSION), gateway.openPurposes)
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
            sessionKey = PdfSessionKey(documentId = 7L, generation = 1L),
            targetWidthPx = 1_000,
            priority = PdfPageRenderPriority.DELAYED_PRELOAD,
            result = CompletableDeferred()
        )
        val visible = PdfRenderJob(
            pageIndex = 0,
            sessionKey = PdfSessionKey(documentId = 7L, generation = 1L),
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

    @Test
    fun `first page render checks versioned preview cache before renderer`() = runBlocking {
        val gateway = FakeSessionGateway()
        val previewCache = RecordingPreviewCache(
            readResult = FirstPagePreviewBitmapResult.Available(
                bitmap = mock(),
                source = FirstPagePreviewCacheSource.DISK,
                fingerprint = testFingerprint()
            )
        )
        val repository = delegate(gateway, previewCache)

        repository.openDocument(documentId = 7L, pdfPath = "secure-ref")
        val result = repository.renderPage(
            documentId = 7L,
            pageIndex = 0,
            targetWidthPx = 1_200,
            priority = PdfPageRenderPriority.VISIBLE
        )

        assertTrue(result is PdfPageResult.Ready)
        assertEquals(listOf(PreviewReadCall(7L, "secure-ref", 0, 1_200)), previewCache.readCalls)
        assertEquals(emptyList<FakeRenderCall>(), gateway.sessions.single().renderCalls)
        repository.close()
    }

    @Test
    fun `a damaged encrypted preview falls back to a renderer render and the write recreates it`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("sec2p-fallback").toFile()
        try {
            val pdf = File(root, "document.pdf").also { it.writeBytes(ByteArray(64) { 1 }) }
            val previewDir = File(root, PdfFirstPagePreviewCache.CACHE_DIR_NAME)
            val cipher = DocumentEnvelopeCipher(object : DocumentEncryptionKeyProvider {
                private val key = javax.crypto.spec.SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
                override fun getOrCreateKey(): javax.crypto.SecretKey = key
            })
            val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) + ByteArray(512) { it.toByte() }
            val previewCache = PdfFirstPagePreviewCacheDelegate(
                cacheDir = previewDir,
                cipher = cipher,
                ioDispatcher = Dispatchers.Unconfined,
                clock = { 1_700_000_000_000L },
                diskStore = FirstPagePreviewDiskStore(
                    directory = previewDir,
                    cipher = cipher,
                    maxDiskBytes = 24L * 1024L * 1024L,
                    clock = { 1_700_000_000_000L },
                    compress = { _, out -> out.write(jpeg); true },
                    decode = { mock() }
                )
            )
            delegate(FakeSessionGateway(renderResult = PdfViewerPageRenderResult.Ready(mock())), previewCache).use { first ->
                first.openDocument(documentId = 7L, pdfPath = pdf.path)
                first.renderPage(documentId = 7L, pageIndex = 0, targetWidthPx = 1_200, priority = PdfPageRenderPriority.VISIBLE)
            }
            val entry = previewDir.listFiles()!!.single { it.extension == "enc" }
            val bytes = entry.readBytes().also { it[it.size - 20] = (it[it.size - 20].toInt() xor 0x01).toByte() }
            entry.writeBytes(bytes)
            previewCache.clearMemoryNow()
            val gateway = FakeSessionGateway(renderResult = PdfViewerPageRenderResult.Ready(mock()))
            val repository = delegate(gateway, previewCache)

            repository.openDocument(documentId = 7L, pdfPath = pdf.path)
            val result = repository.renderPage(
                documentId = 7L,
                pageIndex = 0,
                targetWidthPx = 1_200,
                priority = PdfPageRenderPriority.VISIBLE
            )

            assertTrue(result is PdfPageResult.Ready)
            assertFalse((result as PdfPageResult.Ready).fromCache)
            assertEquals(listOf(FakeRenderCall(0, 1_200)), gateway.sessions.single().renderCalls)
            val recreated = previewDir.listFiles()!!.single { it.extension == "enc" }
            assertTrue(recreated.readBytes().contentEquals(bytes).not())
            assertTrue(cipher.decryptBytes(recreated).contentEquals(jpeg))
            repository.close()
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `fresh first page render populates versioned preview cache`() = runBlocking {
        val gateway = FakeSessionGateway(renderResult = PdfViewerPageRenderResult.Ready(mock()))
        val previewCache = RecordingPreviewCache()
        val repository = delegate(gateway, previewCache)

        repository.openDocument(documentId = 7L, pdfPath = "secure-ref")
        val result = repository.renderPage(
            documentId = 7L,
            pageIndex = 0,
            targetWidthPx = 1_200,
            priority = PdfPageRenderPriority.VISIBLE
        )

        assertTrue(result is PdfPageResult.Ready)
        assertEquals(listOf(PreviewReadCall(7L, "secure-ref", 0, 1_200)), previewCache.readCalls)
        assertEquals(listOf(PreviewRememberCall(7L, "secure-ref", 0, 1_200)), previewCache.rememberCalls)
        assertEquals(listOf(PreviewWriteCall(7L, "secure-ref", 0, 1_200)), previewCache.writeCalls)
        assertNotNull(previewCache.writeBitmaps.single())
        repository.close()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `late render from previous document is not published after opening another document`() = runTest {
        val renderResult = CompletableDeferred<PdfViewerPageRenderResult>()
        val gateway = FakeSessionGateway(renderResultDeferred = renderResult)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repository = PdfPageRepositoryDelegate(
            sessionManager = gateway,
            scope = CoroutineScope(SupervisorJob() + dispatcher),
            ioDispatcher = dispatcher,
            rendererDispatcher = dispatcher
        )

        repository.openDocument(documentId = 1L, pdfPath = "first-secure-ref")
        val firstSession = gateway.sessions.single()
        val staleRender = async {
            repository.renderPage(
                documentId = 1L,
                pageIndex = 0,
                targetWidthPx = 1_200,
                priority = PdfPageRenderPriority.VISIBLE
            )
        }
        runCurrent()

        repository.closeViewerSession(documentId = 1L)
        repository.openDocument(documentId = 2L, pdfPath = "second-secure-ref")
        runCurrent()

        assertFalse(firstSession.closed)

        renderResult.complete(PdfViewerPageRenderResult.Ready(mock()))
        advanceUntilIdle()

        assertEquals(
            PdfPageResult.Error(0, PdfViewerPageRenderError.SESSION_CLOSED),
            staleRender.await()
        )
        assertTrue(firstSession.closed)
        assertFalse(gateway.sessions.last().closed)
        repository.close()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `purge during active render returns closed-session result and clears preview memory`() = runTest {
        val renderResult = CompletableDeferred<PdfViewerPageRenderResult>()
        val gateway = FakeSessionGateway(renderResultDeferred = renderResult)
        val previewCache = RecordingPreviewCache()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repository = PdfPageRepositoryDelegate(
            sessionManager = gateway,
            firstPagePreviewCache = previewCache,
            scope = CoroutineScope(SupervisorJob() + dispatcher),
            ioDispatcher = dispatcher,
            rendererDispatcher = dispatcher
        )

        repository.openDocument(documentId = 7L, pdfPath = "secure-ref")
        val activeSession = gateway.sessions.single()
        val activeRender = async {
            repository.renderPage(
                documentId = 7L,
                pageIndex = 0,
                targetWidthPx = 1_200,
                priority = PdfPageRenderPriority.VISIBLE
            )
        }
        runCurrent()

        repository.purgeSensitiveArtifacts()
        runCurrent()

        assertEquals(1, previewCache.clearMemoryCalls)
        assertFalse(activeSession.closed)

        renderResult.complete(PdfViewerPageRenderResult.Ready(mock()))
        advanceUntilIdle()

        assertEquals(
            PdfPageResult.Error(0, PdfViewerPageRenderError.SESSION_CLOSED),
            activeRender.await()
        )
        assertTrue(activeSession.closed)
        repository.close()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `repository close releases renderer resources after active render completes`() = runTest {
        val renderResult = CompletableDeferred<PdfViewerPageRenderResult>()
        val gateway = FakeSessionGateway(renderResultDeferred = renderResult)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repository = PdfPageRepositoryDelegate(
            sessionManager = gateway,
            scope = CoroutineScope(SupervisorJob() + dispatcher),
            ioDispatcher = dispatcher,
            rendererDispatcher = dispatcher
        )

        repository.openDocument(documentId = 7L, pdfPath = "secure-ref")
        val activeSession = gateway.sessions.single()
        val activeRender = async {
            repository.renderPage(
                documentId = 7L,
                pageIndex = 0,
                targetWidthPx = 1_200,
                priority = PdfPageRenderPriority.VISIBLE
            )
        }
        runCurrent()

        repository.close()
        runCurrent()

        assertFalse(activeSession.closed)

        renderResult.complete(PdfViewerPageRenderResult.Ready(mock()))
        advanceUntilIdle()

        assertEquals(
            PdfPageResult.Error(0, PdfViewerPageRenderError.SESSION_CLOSED),
            activeRender.await()
        )
        assertTrue(activeSession.closed)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `repository close does not cancel pending renderer cleanup from detached session`() = runTest {
        val renderResult = CompletableDeferred<PdfViewerPageRenderResult>()
        val gateway = FakeSessionGateway(renderResultDeferred = renderResult)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repository = PdfPageRepositoryDelegate(
            sessionManager = gateway,
            scope = CoroutineScope(SupervisorJob() + dispatcher),
            ioDispatcher = dispatcher,
            rendererDispatcher = dispatcher
        )

        repository.openDocument(documentId = 7L, pdfPath = "secure-ref")
        val activeSession = gateway.sessions.single()
        val activeRender = async {
            repository.renderPage(
                documentId = 7L,
                pageIndex = 0,
                targetWidthPx = 1_200,
                priority = PdfPageRenderPriority.VISIBLE
            )
        }
        runCurrent()

        repository.closeViewerSession(documentId = 7L)
        runCurrent()
        repository.close()
        runCurrent()

        assertFalse(activeSession.closed)

        renderResult.complete(PdfViewerPageRenderResult.Ready(mock()))
        advanceUntilIdle()

        assertEquals(
            PdfPageResult.Error(0, PdfViewerPageRenderError.SESSION_CLOSED),
            activeRender.await()
        )
        assertTrue(activeSession.closed)
    }

    @Test
    fun `purge sensitive artifacts clears first page preview memory`() = runBlocking {
        val gateway = FakeSessionGateway()
        val previewCache = RecordingPreviewCache()
        val repository = delegate(gateway, previewCache)

        repository.openDocument(documentId = 7L, pdfPath = "secure-ref")
        repository.purgeSensitiveArtifacts()

        assertEquals(1, previewCache.clearMemoryCalls)
        repository.close()
    }

    private fun delegate(
        gateway: PdfViewerSessionGateway,
        previewCache: PdfFirstPagePreviewCacheGateway = RecordingPreviewCache()
    ): PdfPageRepositoryDelegate =
        PdfPageRepositoryDelegate(
            sessionManager = gateway,
            firstPagePreviewCache = previewCache,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            ioDispatcher = Dispatchers.Unconfined,
            rendererDispatcher = Dispatchers.Unconfined
        )
}

private class FakeSessionGateway(
    private val renderResult: PdfViewerPageRenderResult = PdfViewerPageRenderResult.Error(
        PdfViewerPageRenderError.RENDER_FAILED
    ),
    private val renderResultDeferred: CompletableDeferred<PdfViewerPageRenderResult>? = null
) : PdfViewerSessionGateway {
    val sessions = mutableListOf<FakePdfViewerSession>()
    val openPurposes = mutableListOf<ReadablePdfPurpose>()
    var openCount = 0

    override suspend fun openSession(
        pdfPath: String,
        purpose: ReadablePdfPurpose
    ): PdfViewerSessionOpenResult {
        openCount += 1
        openPurposes += purpose
        return FakePdfViewerSession(
            pageCount = 4,
            renderResult = renderResult,
            renderResultDeferred = renderResultDeferred
        )
            .also { sessions += it }
            .let(PdfViewerSessionOpenResult::Success)
    }
}

private class FakePdfViewerSession(
    override val pageCount: Int,
    private val renderResult: PdfViewerPageRenderResult,
    private val renderResultDeferred: CompletableDeferred<PdfViewerPageRenderResult>?
) : PdfViewerSession {
    var closed = false
    val renderCalls = mutableListOf<FakeRenderCall>()

    override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult {
        renderCalls += FakeRenderCall(pageIndex, targetWidthPx)
        return renderResultDeferred?.await() ?: renderResult
    }

    override fun close() {
        closed = true
    }
}

private data class FakeRenderCall(
    val pageIndex: Int,
    val targetWidthPx: Int
)

private class RecordingPreviewCache(
    private val readResult: FirstPagePreviewBitmapResult = FirstPagePreviewBitmapResult.Missing
) : PdfFirstPagePreviewCacheGateway {
    val readCalls = mutableListOf<PreviewReadCall>()
    val rememberCalls = mutableListOf<PreviewRememberCall>()
    val writeCalls = mutableListOf<PreviewWriteCall>()
    val writeBitmaps = mutableListOf<android.graphics.Bitmap>()
    var clearMemoryCalls = 0
    var trimMemoryCalls = 0

    override suspend fun stateFor(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): FirstPagePreviewCacheState = FirstPagePreviewCacheState.Missing

    override suspend fun readBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): FirstPagePreviewBitmapResult {
        readCalls += PreviewReadCall(documentId, pdfPath, pageIndex, targetWidthPx)
        return readResult
    }

    override fun rememberRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: android.graphics.Bitmap
    ) {
        rememberCalls += PreviewRememberCall(documentId, pdfPath, pageIndex, targetWidthPx)
    }

    override suspend fun writeRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: android.graphics.Bitmap
    ): FirstPagePreviewCacheWriteResult {
        writeCalls += PreviewWriteCall(documentId, pdfPath, pageIndex, targetWidthPx)
        writeBitmaps += bitmap
        return FirstPagePreviewCacheWriteResult.WRITTEN
    }

    override suspend fun clearMemory() {
        clearMemoryCalls += 1
    }

    override suspend fun onTrimMemory() {
        trimMemoryCalls += 1
    }
}

private data class PreviewReadCall(
    val documentId: Long,
    val pdfPath: String,
    val pageIndex: Int,
    val targetWidthPx: Int
)

private data class PreviewRememberCall(
    val documentId: Long,
    val pdfPath: String,
    val pageIndex: Int,
    val targetWidthPx: Int
)

private data class PreviewWriteCall(
    val documentId: Long,
    val pdfPath: String,
    val pageIndex: Int,
    val targetWidthPx: Int
)

private fun testFingerprint(): FirstPagePreviewFingerprint =
    FirstPagePreviewFingerprint(
        documentId = 7L,
        contentRevision = "revision",
        schemaVersion = 1,
        pageIndex = 0,
        targetSizeBucket = "w1200",
        qualityBucket = "jpeg84"
    )
