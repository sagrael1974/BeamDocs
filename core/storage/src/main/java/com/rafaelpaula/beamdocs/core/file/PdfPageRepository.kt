package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.Closeable
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfPageRepository @Inject constructor(
    private val sessionManager: PdfViewerSessionManager,
    private val firstPagePreviewCache: PdfFirstPagePreviewCache,
    dispatchers: CoroutineDispatchers,
    privacyLogger: PrivacyLogger
) : Closeable {
    private val delegate = PdfPageRepositoryDelegate(
        sessionManager = sessionManager,
        firstPagePreviewCache = firstPagePreviewCache,
        scope = CoroutineScope(SupervisorJob() + dispatchers.io),
        ioDispatcher = dispatchers.io,
        rendererDispatcher = dispatchers.renderer,
        privacyLogger = privacyLogger
    )

    suspend fun openDocument(
        documentId: Long,
        pdfPath: String,
        purpose: ReadablePdfPurpose = ReadablePdfPurpose.VIEWER_SESSION
    ): PdfPageOpenResult =
        delegate.openDocument(documentId, pdfPath, purpose)

    suspend fun renderPage(
        documentId: Long,
        pageIndex: Int,
        targetWidthPx: Int,
        priority: PdfPageRenderPriority = PdfPageRenderPriority.VISIBLE
    ): PdfPageResult =
        delegate.renderPage(documentId, pageIndex, targetWidthPx, priority)

    suspend fun prefetchAdjacent(documentId: Long, visiblePageIndex: Int, targetWidthPx: Int) {
        delegate.prefetchAdjacent(documentId, visiblePageIndex, targetWidthPx)
    }

    suspend fun closeDocument(documentId: Long, pdfPath: String? = null) {
        delegate.closeDocument(documentId, pdfPath)
    }

    suspend fun closeViewerSession(documentId: Long, pdfPath: String? = null) {
        delegate.closeViewerSession(documentId, pdfPath)
    }

    suspend fun purgeSensitiveArtifacts() {
        delegate.purgeSensitiveArtifacts()
    }

    suspend fun onTrimMemory() {
        delegate.onTrimMemory()
    }

    override fun close() {
        delegate.close()
    }
}

sealed interface PdfPageOpenResult {
    data class Success(
        val pageCount: Int,
        val reusedSession: Boolean
    ) : PdfPageOpenResult

    data class Error(val error: PdfViewerSessionError) : PdfPageOpenResult
}

enum class PdfPageRenderPriority(val rank: Int) {
    VISIBLE(rank = 0),
    ADJACENT_PREFETCH(rank = 1),
    DELAYED_PRELOAD(rank = 2)
}

sealed interface PdfPageResult {
    data class Ready(
        val pageIndex: Int,
        val bitmap: Bitmap,
        val fromCache: Boolean
    ) : PdfPageResult

    data class Error(
        val pageIndex: Int,
        val error: PdfViewerPageRenderError
    ) : PdfPageResult

    data class SessionError(val error: PdfViewerSessionError) : PdfPageResult
}

internal class PdfPageRepositoryDelegate(
    private val sessionManager: PdfViewerSessionGateway,
    private val firstPagePreviewCache: PdfFirstPagePreviewCacheGateway = NoOpPdfFirstPagePreviewCache,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val rendererDispatcher: CoroutineDispatcher,
    private val cachePageCount: Int = PdfProcessingPolicy.VIEWER_CACHE_PAGE_COUNT,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) : Closeable {
    private val mutex = Mutex()
    private val cleanupScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val releaseJobs = mutableSetOf<Job>()
    private var activeSession: ActivePdfDocumentSession? = null
    private val generation = AtomicLong()

    suspend fun openDocument(
        documentId: Long,
        pdfPath: String,
        purpose: ReadablePdfPurpose = ReadablePdfPurpose.VIEWER_SESSION
    ): PdfPageOpenResult {
        val startedAt = TimeSource.Monotonic.markNow()
        return mutex.withLock {
            val current = activeSession
            if (current?.documentId == documentId && current.pdfPath == pdfPath && !current.closed) {
                logOpenTiming(documentId, startedAt, status = "ready", reusedSession = true)
                return@withLock PdfPageOpenResult.Success(
                    pageCount = current.pageCount,
                    reusedSession = true
                )
            }

            current?.detachUi()
            current?.let(::releaseRendererResources)
            activeSession = null

            when (val openResult = sessionManager.openSession(pdfPath, purpose)) {
                is PdfViewerSessionOpenResult.Error -> {
                    logOpenTiming(documentId, startedAt, status = "error", reusedSession = false)
                    PdfPageOpenResult.Error(openResult.error)
                }
                is PdfViewerSessionOpenResult.Success -> {
                    val session = ActivePdfDocumentSession(
                        key = PdfSessionKey(documentId = documentId, generation = generation.incrementAndGet()),
                        documentId = documentId,
                        pdfPath = pdfPath,
                        session = openResult.session,
                        cache = PdfViewerLruCache(maxEntries = cachePageCount.coerceAtLeast(1)),
                        queue = PdfRenderJobQueue()
                    )
                    session.workerJob = scope.launch(rendererDispatcher) {
                        processRenderJobs(session)
                    }
                    activeSession = session
                    logOpenTiming(documentId, startedAt, status = "ready", reusedSession = false)
                    PdfPageOpenResult.Success(
                        pageCount = session.pageCount,
                        reusedSession = false
                    )
                }
            }
        }
    }

    suspend fun renderPage(
        documentId: Long,
        pageIndex: Int,
        targetWidthPx: Int,
        priority: PdfPageRenderPriority
    ): PdfPageResult {
        val startedAt = TimeSource.Monotonic.markNow()
        val session = mutex.withLock { activeSession?.takeIf { it.documentId == documentId && !it.closed } }
            ?: return PdfPageResult.SessionError(PdfViewerSessionError.SOURCE_UNAVAILABLE).also { result ->
                logRenderRequestTiming(documentId, startedAt, pageIndex, priority, status = "session_error", fromCache = false)
                if (pageIndex == FIRST_PAGE_INDEX) {
                    logFirstPageRenderTiming(documentId, startedAt, status = "error", fromCache = false)
                }
            }

        session.cache[pageIndex]?.let { bitmap ->
            logRenderRequestTiming(documentId, startedAt, pageIndex, priority, status = "cache", fromCache = true)
            if (pageIndex == FIRST_PAGE_INDEX) {
                logFirstPageRenderTiming(documentId, startedAt, status = "ready", fromCache = true)
            }
            return PdfPageResult.Ready(pageIndex = pageIndex, bitmap = bitmap, fromCache = true)
        }

        if (pageIndex == FIRST_PAGE_INDEX) {
            when (
                val cachedPreview = firstPagePreviewCache.readBitmap(
                    documentId = documentId,
                    pdfPath = session.pdfPath,
                    pageIndex = pageIndex,
                    targetWidthPx = targetWidthPx
                )
            ) {
                is FirstPagePreviewBitmapResult.Available -> {
                    session.cache[pageIndex] = cachedPreview.bitmap
                    logRenderRequestTiming(documentId, startedAt, pageIndex, priority, status = "preview_cache", fromCache = true)
                    logFirstPageRenderTiming(documentId, startedAt, status = "ready", fromCache = true)
                    return PdfPageResult.Ready(pageIndex = pageIndex, bitmap = cachedPreview.bitmap, fromCache = true)
                }
                FirstPagePreviewBitmapResult.Locked,
                FirstPagePreviewBitmapResult.Missing,
                FirstPagePreviewBitmapResult.Stale,
                is FirstPagePreviewBitmapResult.Failed -> Unit
            }
        }

        val deferred = CompletableDeferred<PdfPageResult>()
        val sessionKey = session.key
        session.queue.enqueue(
            PdfRenderJob(
                sessionKey = sessionKey,
                pageIndex = pageIndex,
                targetWidthPx = targetWidthPx,
                priority = priority,
                result = deferred
            )
        )
        return deferred.await().let { result ->
            val safeResult = if (isCurrentSession(sessionKey)) {
                result
            } else {
                PdfPageResult.Error(pageIndex, PdfViewerPageRenderError.SESSION_CLOSED)
            }
            val status = when (result) {
                is PdfPageResult.Ready -> "ready"
                is PdfPageResult.Error -> "page_error"
                is PdfPageResult.SessionError -> "session_error"
            }
            val fromCache = (result as? PdfPageResult.Ready)?.fromCache == true
            logRenderRequestTiming(documentId, startedAt, pageIndex, priority, status, fromCache)
            if (pageIndex == FIRST_PAGE_INDEX) {
                logFirstPageRenderTiming(documentId, startedAt, status, fromCache)
            }
            safeResult
        }
    }

    suspend fun prefetchAdjacent(documentId: Long, visiblePageIndex: Int, targetWidthPx: Int) {
        val session = mutex.withLock { activeSession?.takeIf { it.documentId == documentId && !it.closed } }
            ?: return

        ((visiblePageIndex - ADJACENT_PREFETCH_RADIUS)..(visiblePageIndex + ADJACENT_PREFETCH_RADIUS))
            .filterNot { pageIndex -> pageIndex == visiblePageIndex }
            .filter { pageIndex -> pageIndex in 0 until session.pageCount }
            .filterNot { pageIndex -> session.cache.containsKey(pageIndex) }
            .also { candidates ->
                logPrefetchTiming(documentId, visiblePageIndex, candidates.size)
            }
            .forEach { pageIndex ->
                session.queue.enqueue(
                    PdfRenderJob(
                        sessionKey = session.key,
                        pageIndex = pageIndex,
                        targetWidthPx = targetWidthPx,
                        priority = PdfPageRenderPriority.ADJACENT_PREFETCH,
                        result = CompletableDeferred()
                    )
                )
            }
    }

    suspend fun closeDocument(documentId: Long, pdfPath: String? = null) {
        closeViewerSession(documentId, pdfPath)
    }

    suspend fun closeViewerSession(documentId: Long, pdfPath: String? = null) {
        val detached = mutex.withLock {
            activeSession
                ?.takeIf { it.documentId == documentId && (pdfPath == null || it.pdfPath == pdfPath) }
                ?.also { session ->
                    session.detachUi()
                    if (activeSession?.key == session.key) {
                        activeSession = null
                    }
                }
        }
        detached?.let(::releaseRendererResources)
    }

    suspend fun purgeSensitiveArtifacts() {
        val detached = mutex.withLock {
            activeSession?.also { session ->
                session.detachUi()
                activeSession = null
            }
        }
        firstPagePreviewCache.clearMemory()
        detached?.let(::releaseRendererResources)
    }

    suspend fun onTrimMemory() {
        firstPagePreviewCache.onTrimMemory()
    }

    override fun close() {
        val current = activeSession
        activeSession = null
        current?.detachUi()
        current?.let(::releaseRendererResources)
        val pendingReleaseJobs = synchronized(releaseJobs) { releaseJobs.toList() }
        cleanupScope.launch {
            pendingReleaseJobs.forEach { job -> job.join() }
            scope.cancel()
            cleanupScope.cancel()
        }
    }

    private suspend fun processRenderJobs(session: ActivePdfDocumentSession) {
        while (!session.closed) {
            val job = session.queue.take() ?: return
            val startedAt = TimeSource.Monotonic.markNow()
            if (session.closed || job.sessionKey != session.key || !isCurrentSession(job.sessionKey)) {
                job.result.complete(PdfPageResult.Error(job.pageIndex, PdfViewerPageRenderError.SESSION_CLOSED))
                logRenderWorkerTiming(startedAt, job.pageIndex, job.priority, status = "session_closed", fromCache = false)
                continue
            }
            val cached = session.cache[job.pageIndex]
            if (cached != null) {
                job.result.complete(
                    PdfPageResult.Ready(pageIndex = job.pageIndex, bitmap = cached, fromCache = true)
                )
                logRenderWorkerTiming(startedAt, job.pageIndex, job.priority, status = "cache", fromCache = true)
                continue
            }

            when (val renderResult = session.session.renderPage(job.pageIndex, job.targetWidthPx)) {
                is PdfViewerPageRenderResult.Error -> {
                    val error = if (isCurrentSession(job.sessionKey)) {
                        renderResult.error
                    } else {
                        PdfViewerPageRenderError.SESSION_CLOSED
                    }
                    job.result.complete(PdfPageResult.Error(job.pageIndex, error))
                    logRenderWorkerTiming(startedAt, job.pageIndex, job.priority, status = "page_error", fromCache = false)
                }
                is PdfViewerPageRenderResult.Ready -> {
                    if (isCurrentSession(job.sessionKey)) {
                        session.cache[job.pageIndex] = renderResult.bitmap
                        if (job.pageIndex == FIRST_PAGE_INDEX) {
                            firstPagePreviewCache.rememberRenderedBitmap(
                                documentId = session.documentId,
                                pdfPath = session.pdfPath,
                                pageIndex = job.pageIndex,
                                targetWidthPx = job.targetWidthPx,
                                bitmap = renderResult.bitmap
                            )
                            scope.launch(ioDispatcher) {
                                firstPagePreviewCache.writeRenderedBitmap(
                                    documentId = session.documentId,
                                    pdfPath = session.pdfPath,
                                    pageIndex = job.pageIndex,
                                    targetWidthPx = job.targetWidthPx,
                                    bitmap = renderResult.bitmap
                                )
                            }
                        }
                        job.result.complete(
                            PdfPageResult.Ready(
                                pageIndex = job.pageIndex,
                                bitmap = renderResult.bitmap,
                                fromCache = false
                            )
                        )
                        logRenderWorkerTiming(startedAt, job.pageIndex, job.priority, status = "ready", fromCache = false)
                    } else {
                        renderResult.bitmap.recycle()
                        job.result.complete(PdfPageResult.Error(job.pageIndex, PdfViewerPageRenderError.SESSION_CLOSED))
                        logRenderWorkerTiming(startedAt, job.pageIndex, job.priority, status = "session_closed", fromCache = false)
                    }
                }
            }
        }
    }

    private suspend fun isCurrentSession(key: PdfSessionKey): Boolean =
        mutex.withLock { activeSession?.key == key && activeSession?.closed == false }

    private fun releaseRendererResources(session: ActivePdfDocumentSession) {
        val releaseJob = cleanupScope.launch {
            session.releaseRendererResourcesAfterWorkerStops()
        }
        synchronized(releaseJobs) {
            releaseJobs += releaseJob
        }
        releaseJob.invokeOnCompletion {
            synchronized(releaseJobs) {
                releaseJobs -= releaseJob
            }
        }
    }

    private fun logOpenTiming(
        documentId: Long,
        startedAt: TimeMark,
        status: String,
        reusedSession: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("pdf_page_open_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(status),
                "reused" to PrivacySafeString.flag(reusedSession),
                "dispatcher" to PrivacySafeString.safe("io")
            )
        )
    }

    private fun logFirstPageRenderTiming(
        documentId: Long,
        startedAt: TimeMark,
        status: String,
        fromCache: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("pdf_first_page_render_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(status),
                "fromCache" to PrivacySafeString.flag(fromCache),
                "dispatcher" to PrivacySafeString.safe(if (fromCache) "io" else "renderer")
            )
        )
    }

    private fun logRenderRequestTiming(
        documentId: Long,
        startedAt: TimeMark,
        pageIndex: Int,
        priority: PdfPageRenderPriority,
        status: String,
        fromCache: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("pdf_render_request_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "pageIndex" to PrivacySafeString.count(pageIndex),
                "priority" to PrivacySafeString.safe(priority.name.lowercase()),
                "status" to PrivacySafeString.safe(status),
                "fromCache" to PrivacySafeString.flag(fromCache),
                "dispatcher" to PrivacySafeString.safe(if (fromCache) "io" else "renderer")
            )
        )
    }

    private fun logRenderWorkerTiming(
        startedAt: TimeMark,
        pageIndex: Int,
        priority: PdfPageRenderPriority,
        status: String,
        fromCache: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("pdf_render_worker_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "pageIndex" to PrivacySafeString.count(pageIndex),
                "priority" to PrivacySafeString.safe(priority.name.lowercase()),
                "status" to PrivacySafeString.safe(status),
                "fromCache" to PrivacySafeString.flag(fromCache),
                "dispatcher" to PrivacySafeString.safe("renderer")
            )
        )
    }

    private fun logPrefetchTiming(
        documentId: Long,
        visiblePageIndex: Int,
        enqueueCount: Int
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("pdf_prefetch_enqueue_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
                "visiblePageIndex" to PrivacySafeString.count(visiblePageIndex),
                "enqueueCount" to PrivacySafeString.count(enqueueCount),
                "dispatcher" to PrivacySafeString.safe("io")
            )
        )
    }
}

private class ActivePdfDocumentSession(
    val key: PdfSessionKey,
    val documentId: Long,
    val pdfPath: String,
    val session: PdfViewerSession,
    val cache: PdfViewerLruCache<Int, Bitmap>,
    val queue: PdfRenderJobQueue
) : Closeable {
    val pageCount: Int = session.pageCount
    var workerJob: Job? = null
    var closed: Boolean = false
        private set

    fun detachUi() {
        if (closed) return
        closed = true
        queue.close(PdfViewerPageRenderError.SESSION_CLOSED)
        cache.clear()
    }

    fun releaseRendererResources() {
        session.close()
    }

    suspend fun releaseRendererResourcesAfterWorkerStops() {
        workerJob?.join()
        releaseRendererResources()
    }

    override fun close() {
        detachUi()
        releaseRendererResources()
    }
}

internal data class PdfSessionKey(
    val documentId: Long,
    val generation: Long
)

internal class PdfViewerLruCache<K, V>(
    private val maxEntries: Int
) {
    private val entries = object : LinkedHashMap<K, V>(maxEntries, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>): Boolean =
            size > maxEntries
    }

    operator fun get(key: K): V? = synchronized(this) { entries[key] }

    operator fun set(key: K, value: V) {
        synchronized(this) {
            entries[key] = value
        }
    }

    fun containsKey(key: K): Boolean = synchronized(this) { entries.containsKey(key) }

    fun keys(): List<K> = synchronized(this) { entries.keys.toList() }

    fun clear() {
        synchronized(this) {
            entries.clear()
        }
    }

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}

private const val ADJACENT_PREFETCH_RADIUS = 2
private const val FIRST_PAGE_INDEX = 0

private object NoOpPdfFirstPagePreviewCache : PdfFirstPagePreviewCacheGateway {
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
    ): FirstPagePreviewBitmapResult = FirstPagePreviewBitmapResult.Missing

    override fun rememberRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: Bitmap
    ) = Unit

    override suspend fun writeRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: Bitmap
    ): FirstPagePreviewCacheWriteResult = FirstPagePreviewCacheWriteResult.SKIPPED

    override suspend fun clearMemory() = Unit

    override suspend fun onTrimMemory() = Unit
}

internal class PdfRenderJobQueue {
    private val sequence = AtomicLong()
    private val signal = Channel<Unit>(capacity = Channel.CONFLATED)
    private val jobs = mutableListOf<PdfRenderJob>()
    private var closed = false

    fun enqueue(job: PdfRenderJob) {
        synchronized(this) {
            if (closed) {
                job.result.complete(PdfPageResult.Error(job.pageIndex, PdfViewerPageRenderError.SESSION_CLOSED))
                return
            }
            jobs += job.copy(sequence = sequence.getAndIncrement())
        }
        signal.trySend(Unit)
    }

    suspend fun take(): PdfRenderJob? {
        while (true) {
            synchronized(this) {
                if (jobs.isNotEmpty()) {
                    val next = jobs
                        .minWith(compareBy<PdfRenderJob> { it.priority.rank }.thenBy { it.sequence })
                    jobs.remove(next)
                    return next
                }
                if (closed) return null
            }
            signal.receiveCatching().getOrNull() ?: return null
        }
    }

    fun close(error: PdfViewerPageRenderError) {
        val pending = synchronized(this) {
            if (closed) {
                emptyList()
            } else {
                closed = true
                val copy = jobs.toList()
                jobs.clear()
                copy
            }
        }
        pending.forEach { job ->
            job.result.complete(PdfPageResult.Error(job.pageIndex, error))
        }
        signal.close()
    }
}

internal data class PdfRenderJob(
    val sessionKey: PdfSessionKey,
    val pageIndex: Int,
    val targetWidthPx: Int,
    val priority: PdfPageRenderPriority,
    val result: CompletableDeferred<PdfPageResult>,
    val sequence: Long = 0L
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PdfPageRepositoryEntryPoint {
    fun pdfPageRepository(): PdfPageRepository
}

object PdfPageRepositoryEntryPoints {
    fun from(context: Context): PdfPageRepository =
        EntryPointAccessors
            .fromApplication(context.applicationContext, PdfPageRepositoryEntryPoint::class.java)
            .pdfPageRepository()
}
