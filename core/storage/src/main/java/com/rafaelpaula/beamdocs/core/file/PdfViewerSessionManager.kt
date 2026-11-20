package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Trace
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import javax.inject.Inject

class PdfViewerSessionManager @Inject constructor(
    private val documentStore: SecureDocumentStore,
    dispatchers: CoroutineDispatchers,
    privacyLogger: PrivacyLogger
) : PdfViewerSessionGateway {
    private val delegate = PdfViewerSessionManagerDelegate(
        documentStore = documentStore,
        rendererFactory = AndroidPdfViewerRendererFactory(),
        bitmapRenderer = AndroidPdfViewerBitmapRenderer(),
        ioDispatcher = dispatchers.io,
        rendererDispatcher = dispatchers.renderer,
        privacyLogger = privacyLogger
    )

    suspend fun <T> withSession(
        pdfPath: String,
        block: suspend (PdfViewerSession) -> T
    ): PdfViewerSessionResult<T> =
        delegate.withSession(pdfPath, block)

    override suspend fun openSession(
        pdfPath: String,
        purpose: ReadablePdfPurpose
    ): PdfViewerSessionOpenResult =
        delegate.openSession(pdfPath, purpose)
}

/**
 * Opening a PDF session, as everything above storage sees it.
 *
 * Public so a feature can depend on the contract rather than on
 * [PdfViewerSessionManager]: a session owner is only testable with a hand-written fake if the
 * thing it opens sessions through is an interface. The renderer, the readable scope and the
 * descriptor stay inside this module either way.
 */
interface PdfViewerSessionGateway {
    suspend fun openSession(
        pdfPath: String,
        purpose: ReadablePdfPurpose = ReadablePdfPurpose.VIEWER_SESSION
    ): PdfViewerSessionOpenResult
}

sealed interface PdfViewerSessionResult<out T> {
    data class Success<T>(val value: T) : PdfViewerSessionResult<T>
    data class Error(val error: PdfViewerSessionError) : PdfViewerSessionResult<Nothing>
}

sealed interface PdfViewerSessionOpenResult {
    data class Success(val session: PdfViewerSession) : PdfViewerSessionOpenResult
    data class Error(val error: PdfViewerSessionError) : PdfViewerSessionOpenResult
}

enum class PdfViewerSessionError {
    SOURCE_UNAVAILABLE,
    OPEN_FAILED,
    EMPTY_DOCUMENT
}

interface PdfViewerSession : Closeable {
    val pageCount: Int

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult
}

sealed interface PdfViewerPageRenderResult {
    data class Ready(val bitmap: Bitmap) : PdfViewerPageRenderResult
    data class Error(val error: PdfViewerPageRenderError) : PdfViewerPageRenderResult
}

enum class PdfViewerPageRenderError {
    PAGE_OUT_OF_RANGE,
    RENDER_FAILED,
    SESSION_CLOSED
}

internal class PdfViewerSessionManagerDelegate(
    private val documentStore: SecureDocumentStore,
    private val rendererFactory: PdfViewerRendererFactory,
    private val bitmapRenderer: PdfViewerBitmapRenderer,
    private val ioDispatcher: CoroutineDispatcher,
    private val rendererDispatcher: CoroutineDispatcher,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) {
    suspend fun <T> withSession(
        pdfPath: String,
        block: suspend (PdfViewerSession) -> T
    ): PdfViewerSessionResult<T> =
        withContext(ioDispatcher) {
            when (val openResult = openSession(pdfPath)) {
                is PdfViewerSessionOpenResult.Error -> PdfViewerSessionResult.Error(openResult.error)
                is PdfViewerSessionOpenResult.Success -> {
                    val session = openResult.session
                    try {
                        PdfViewerSessionResult.Success(block(session))
                    } finally {
                        session.close()
                    }
                }
            }
        }

    suspend fun openSession(
        pdfPath: String,
        purpose: ReadablePdfPurpose = ReadablePdfPurpose.VIEWER_SESSION
    ): PdfViewerSessionOpenResult =
        withContext(ioDispatcher) {
            val startedAt = TimeSource.Monotonic.markNow()
            val readableStartedAt = TimeSource.Monotonic.markNow()
            val readableScope = traceStorageSection("PdfWorkspace.ReadableScope.IO") {
                documentStore.openReadablePdfScope(
                    pdfPath = pdfPath,
                    purpose = purpose
                )
            } ?: run {
                logViewerSessionReadableTiming(readableStartedAt, status = "source_unavailable")
                logViewerSessionOpenTiming(startedAt, status = "source_unavailable", pageCount = 0)
                return@withContext PdfViewerSessionOpenResult.Error(PdfViewerSessionError.SOURCE_UNAVAILABLE)
            }
            logViewerSessionReadableTiming(readableStartedAt, status = "ready")

            val rendererStartedAt = TimeSource.Monotonic.markNow()
            val renderer = try {
                withContext(rendererDispatcher) {
                    traceStorageSection("PdfRenderer.Open.Renderer") {
                        rendererFactory.open(readableScope.file)
                    }
                }
            } catch (cancellation: CancellationException) {
                readableScope.close()
                throw cancellation
            } catch (_: Throwable) {
                readableScope.close()
                logViewerRendererOpenTiming(rendererStartedAt, status = "failed", pageCount = 0)
                logViewerSessionOpenTiming(startedAt, status = "open_failed", pageCount = 0)
                return@withContext PdfViewerSessionOpenResult.Error(PdfViewerSessionError.OPEN_FAILED)
            }
            logViewerRendererOpenTiming(rendererStartedAt, status = "ready", pageCount = renderer.pageCount)

            if (renderer.pageCount <= 0) {
                renderer.close()
                readableScope.close()
                logViewerSessionOpenTiming(startedAt, status = "empty", pageCount = 0)
                return@withContext PdfViewerSessionOpenResult.Error(PdfViewerSessionError.EMPTY_DOCUMENT)
            }

            logViewerSessionOpenTiming(startedAt, status = "ready", pageCount = renderer.pageCount)
            PdfViewerSessionOpenResult.Success(
                DefaultPdfViewerSession(
                    renderer = renderer,
                    bitmapRenderer = bitmapRenderer,
                    readableScope = readableScope,
                    rendererDispatcher = rendererDispatcher,
                    privacyLogger = privacyLogger
                )
            )
        }

    private fun logViewerSessionReadableTiming(startedAt: TimeMark, status: String) {
        privacyLogger.debug(
            SafeErrorCode.of("pdf_viewer_readable_scope_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(status),
                "dispatcher" to PrivacySafeString.safe("io")
            )
        )
    }

    private fun logViewerRendererOpenTiming(startedAt: TimeMark, status: String, pageCount: Int) {
        privacyLogger.debug(
            SafeErrorCode.of("pdf_renderer_open_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(status),
                "pageCount" to PrivacySafeString.count(pageCount),
                "dispatcher" to PrivacySafeString.safe("renderer")
            )
        )
    }

    private fun logViewerSessionOpenTiming(startedAt: TimeMark, status: String, pageCount: Int) {
        privacyLogger.debug(
            SafeErrorCode.of("pdf_viewer_session_open_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(status),
                "pageCount" to PrivacySafeString.count(pageCount),
                "dispatcher" to PrivacySafeString.safe("io")
            )
        )
    }
}

private class DefaultPdfViewerSession(
    private val renderer: PdfViewerRenderer,
    private val bitmapRenderer: PdfViewerBitmapRenderer,
    private val readableScope: ReadablePdfScope,
    private val rendererDispatcher: CoroutineDispatcher,
    private val privacyLogger: PrivacyLogger
) : PdfViewerSession {
    private val renderMutex = Mutex()
    private var closed = false

    override val pageCount: Int = renderer.pageCount

    override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult =
        renderMutex.withLock {
            withContext(rendererDispatcher) {
                val startedAt = TimeSource.Monotonic.markNow()
                if (closed) {
                    logRenderTiming(startedAt, pageIndex, targetWidthPx, status = "session_closed")
                    return@withContext PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.SESSION_CLOSED)
                }
                if (pageIndex !in 0 until pageCount) {
                    logRenderTiming(startedAt, pageIndex, targetWidthPx, status = "out_of_range")
                    return@withContext PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.PAGE_OUT_OF_RANGE)
                }

                var page: PdfViewerPage? = null
                try {
                    page = traceStorageSection("PdfRenderer.OpenPage.Renderer") {
                        renderer.openPage(pageIndex)
                    }
                    val size = PdfProcessingPolicy.calculateViewerRenderSize(
                        pageWidth = page.width,
                        pageHeight = page.height,
                        targetWidth = targetWidthPx
                    )
                    PdfViewerPageRenderResult.Ready(
                        traceStorageSection("PdfRenderer.RenderPage.Renderer") {
                            bitmapRenderer.render(page, size.width, size.height)
                        }
                    ).also {
                        logRenderTiming(startedAt, pageIndex, targetWidthPx, status = "ready")
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Throwable) {
                    logRenderTiming(startedAt, pageIndex, targetWidthPx, status = "failed")
                    PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)
                } finally {
                    page?.close()
                }
            }
        }

    override fun close() {
        if (closed) return
        closed = true
        try {
            renderer.close()
        } finally {
            readableScope.close()
        }
    }

    private fun logRenderTiming(
        startedAt: TimeMark,
        pageIndex: Int,
        targetWidthPx: Int,
        status: String
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("pdf_page_render_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "pageIndex" to PrivacySafeString.count(pageIndex),
                "targetWidthPx" to PrivacySafeString.count(targetWidthPx),
                "status" to PrivacySafeString.safe(status),
                "dispatcher" to PrivacySafeString.safe("renderer")
            )
        )
    }
}

private inline fun <T> traceStorageSection(name: String, block: () -> T): T {
    val tracing = try {
        Trace.beginSection(name)
        true
    } catch (_: Throwable) {
        false
    }
    return try {
        block()
    } finally {
        if (tracing) {
            try {
                Trace.endSection()
            } catch (_: Throwable) {
                // Local JVM tests do not provide Android tracing.
            }
        }
    }
}

internal interface PdfViewerRendererFactory {
    fun open(pdfFile: File): PdfViewerRenderer
}

internal interface PdfViewerRenderer : Closeable {
    val pageCount: Int

    fun openPage(pageIndex: Int): PdfViewerPage
}

internal interface PdfViewerPage : Closeable {
    val width: Int
    val height: Int

    fun render(bitmap: Bitmap)
}

internal interface PdfViewerBitmapRenderer {
    fun render(page: PdfViewerPage, width: Int, height: Int): Bitmap
}

private class AndroidPdfViewerRendererFactory : PdfViewerRendererFactory {
    override fun open(pdfFile: File): PdfViewerRenderer {
        val descriptor = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            AndroidPdfViewerRenderer(descriptor, PdfRenderer(descriptor))
        } catch (throwable: Throwable) {
            descriptor.close()
            throw throwable
        }
    }
}

private class AndroidPdfViewerRenderer(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer
) : PdfViewerRenderer {
    override val pageCount: Int
        get() = renderer.pageCount

    override fun openPage(pageIndex: Int): PdfViewerPage =
        AndroidPdfViewerPage(renderer.openPage(pageIndex))

    override fun close() {
        try {
            renderer.close()
        } finally {
            descriptor.close()
        }
    }
}

private class AndroidPdfViewerPage(
    private val page: PdfRenderer.Page
) : PdfViewerPage {
    override val width: Int
        get() = page.width

    override val height: Int
        get() = page.height

    override fun render(bitmap: Bitmap) {
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
    }

    override fun close() {
        page.close()
    }
}

private class AndroidPdfViewerBitmapRenderer : PdfViewerBitmapRenderer {
    override fun render(page: PdfViewerPage, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(
            width.coerceAtLeast(1),
            height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap)
        return bitmap
    }
}
