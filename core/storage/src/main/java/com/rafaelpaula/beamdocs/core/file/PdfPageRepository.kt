package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
    private val sessionManager: PdfViewerSessionManager
) : Closeable {
    private val delegate = PdfPageRepositoryDelegate(
        sessionManager = sessionManager,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        dispatcher = Dispatchers.IO
    )

    suspend fun openDocument(documentId: Long, pdfPath: String): PdfPageOpenResult =
        delegate.openDocument(documentId, pdfPath)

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

    suspend fun closeDocument(documentId: Long) {
        delegate.closeDocument(documentId)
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
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    private val cachePageCount: Int = PdfProcessingPolicy.VIEWER_CACHE_PAGE_COUNT
) : Closeable {
    private val mutex = Mutex()
    private var activeSession: ActivePdfDocumentSession? = null

    suspend fun openDocument(documentId: Long, pdfPath: String): PdfPageOpenResult =
        mutex.withLock {
            val current = activeSession
            if (current?.documentId == documentId && !current.closed) {
                return@withLock PdfPageOpenResult.Success(
                    pageCount = current.pageCount,
                    reusedSession = true
                )
            }

            current?.close()
            activeSession = null

            when (val openResult = sessionManager.openSession(pdfPath)) {
                is PdfViewerSessionOpenResult.Error -> PdfPageOpenResult.Error(openResult.error)
                is PdfViewerSessionOpenResult.Success -> {
                    val session = ActivePdfDocumentSession(
                        documentId = documentId,
                        session = openResult.session,
                        cache = PdfViewerLruCache(maxEntries = cachePageCount.coerceAtLeast(1)),
                        queue = PdfRenderJobQueue()
                    )
                    session.workerJob = scope.launch(dispatcher) {
                        processRenderJobs(session)
                    }
                    activeSession = session
                    PdfPageOpenResult.Success(
                        pageCount = session.pageCount,
                        reusedSession = false
                    )
                }
            }
        }

    suspend fun renderPage(
        documentId: Long,
        pageIndex: Int,
        targetWidthPx: Int,
        priority: PdfPageRenderPriority
    ): PdfPageResult {
        val session = mutex.withLock { activeSession?.takeIf { it.documentId == documentId && !it.closed } }
            ?: return PdfPageResult.SessionError(PdfViewerSessionError.SOURCE_UNAVAILABLE)

        session.cache[pageIndex]?.let { bitmap ->
            return PdfPageResult.Ready(pageIndex = pageIndex, bitmap = bitmap, fromCache = true)
        }

        val deferred = CompletableDeferred<PdfPageResult>()
        session.queue.enqueue(
            PdfRenderJob(
                pageIndex = pageIndex,
                targetWidthPx = targetWidthPx,
                priority = priority,
                result = deferred
            )
        )
        return deferred.await()
    }

    suspend fun prefetchAdjacent(documentId: Long, visiblePageIndex: Int, targetWidthPx: Int) {
        val session = mutex.withLock { activeSession?.takeIf { it.documentId == documentId && !it.closed } }
            ?: return

        ((visiblePageIndex - ADJACENT_PREFETCH_RADIUS)..(visiblePageIndex + ADJACENT_PREFETCH_RADIUS))
            .filterNot { pageIndex -> pageIndex == visiblePageIndex }
            .filter { pageIndex -> pageIndex in 0 until session.pageCount }
            .filterNot { pageIndex -> session.cache.containsKey(pageIndex) }
            .forEach { pageIndex ->
                session.queue.enqueue(
                    PdfRenderJob(
                        pageIndex = pageIndex,
                        targetWidthPx = targetWidthPx,
                        priority = PdfPageRenderPriority.ADJACENT_PREFETCH,
                        result = CompletableDeferred()
                    )
                )
            }
    }

    suspend fun closeDocument(documentId: Long) {
        mutex.withLock {
            activeSession
                ?.takeIf { it.documentId == documentId }
                ?.close()
            if (activeSession?.documentId == documentId) {
                activeSession = null
            }
        }
    }

    override fun close() {
        val current = activeSession
        activeSession = null
        current?.close()
        scope.cancel()
    }

    private suspend fun processRenderJobs(session: ActivePdfDocumentSession) {
        while (!session.closed) {
            val job = session.queue.take() ?: return
            if (session.closed) {
                job.result.complete(PdfPageResult.Error(job.pageIndex, PdfViewerPageRenderError.SESSION_CLOSED))
                continue
            }
            val cached = session.cache[job.pageIndex]
            if (cached != null) {
                job.result.complete(
                    PdfPageResult.Ready(pageIndex = job.pageIndex, bitmap = cached, fromCache = true)
                )
                continue
            }

            when (val renderResult = session.session.renderPage(job.pageIndex, job.targetWidthPx)) {
                is PdfViewerPageRenderResult.Error -> {
                    job.result.complete(PdfPageResult.Error(job.pageIndex, renderResult.error))
                }
                is PdfViewerPageRenderResult.Ready -> {
                    session.cache[job.pageIndex] = renderResult.bitmap
                    job.result.complete(
                        PdfPageResult.Ready(
                            pageIndex = job.pageIndex,
                            bitmap = renderResult.bitmap,
                            fromCache = false
                        )
                    )
                }
            }
        }
    }
}

private class ActivePdfDocumentSession(
    val documentId: Long,
    val session: PdfViewerSession,
    val cache: PdfViewerLruCache<Int, Bitmap>,
    val queue: PdfRenderJobQueue
) : Closeable {
    val pageCount: Int = session.pageCount
    var workerJob: Job? = null
    var closed: Boolean = false
        private set

    override fun close() {
        if (closed) return
        closed = true
        queue.close(PdfViewerPageRenderError.SESSION_CLOSED)
        workerJob?.cancel()
        cache.clear()
        session.close()
    }
}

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
    val pageIndex: Int,
    val targetWidthPx: Int,
    val priority: PdfPageRenderPriority,
    val result: CompletableDeferred<PdfPageResult>,
    val sequence: Long = 0L
)
