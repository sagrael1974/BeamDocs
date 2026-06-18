package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import javax.inject.Inject

class PdfViewerSessionManager @Inject constructor(
    private val documentStore: SecureDocumentStore
) : PdfViewerSessionGateway {
    private val delegate = PdfViewerSessionManagerDelegate(
        documentStore = documentStore,
        rendererFactory = AndroidPdfViewerRendererFactory(),
        bitmapRenderer = AndroidPdfViewerBitmapRenderer(),
        dispatcher = Dispatchers.IO
    )

    suspend fun <T> withSession(
        pdfPath: String,
        block: suspend (PdfViewerSession) -> T
    ): PdfViewerSessionResult<T> =
        delegate.withSession(pdfPath, block)

    override suspend fun openSession(pdfPath: String): PdfViewerSessionOpenResult =
        delegate.openSession(pdfPath)
}

internal interface PdfViewerSessionGateway {
    suspend fun openSession(pdfPath: String): PdfViewerSessionOpenResult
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
    private val dispatcher: CoroutineDispatcher
) {
    suspend fun <T> withSession(
        pdfPath: String,
        block: suspend (PdfViewerSession) -> T
    ): PdfViewerSessionResult<T> =
        withContext(dispatcher) {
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

    suspend fun openSession(pdfPath: String): PdfViewerSessionOpenResult =
        withContext(dispatcher) {
            val readableScope = documentStore.openReadablePdfScope(
                pdfPath = pdfPath,
                purpose = ReadablePdfPurpose.PREVIEW_RENDER
            ) ?: return@withContext PdfViewerSessionOpenResult.Error(PdfViewerSessionError.SOURCE_UNAVAILABLE)

            val renderer = try {
                rendererFactory.open(readableScope.file)
            } catch (cancellation: CancellationException) {
                readableScope.close()
                throw cancellation
            } catch (_: Throwable) {
                readableScope.close()
                return@withContext PdfViewerSessionOpenResult.Error(PdfViewerSessionError.OPEN_FAILED)
            }

            if (renderer.pageCount <= 0) {
                renderer.close()
                readableScope.close()
                return@withContext PdfViewerSessionOpenResult.Error(PdfViewerSessionError.EMPTY_DOCUMENT)
            }

            PdfViewerSessionOpenResult.Success(
                DefaultPdfViewerSession(
                    renderer = renderer,
                    bitmapRenderer = bitmapRenderer,
                    readableScope = readableScope
                )
            )
        }
}

private class DefaultPdfViewerSession(
    private val renderer: PdfViewerRenderer,
    private val bitmapRenderer: PdfViewerBitmapRenderer,
    private val readableScope: ReadablePdfScope
) : PdfViewerSession {
    private val renderMutex = Mutex()
    private var closed = false

    override val pageCount: Int = renderer.pageCount

    override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult =
        renderMutex.withLock {
            if (closed) {
                return@withLock PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.SESSION_CLOSED)
            }
            if (pageIndex !in 0 until pageCount) {
                return@withLock PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.PAGE_OUT_OF_RANGE)
            }

            var page: PdfViewerPage? = null
            try {
                page = renderer.openPage(pageIndex)
                val size = PdfProcessingPolicy.calculateViewerRenderSize(
                    pageWidth = page.width,
                    pageHeight = page.height,
                    targetWidth = targetWidthPx
                )
                PdfViewerPageRenderResult.Ready(
                    bitmapRenderer.render(page, size.width, size.height)
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)
            } finally {
                page?.close()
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
