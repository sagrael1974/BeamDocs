package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

/**
 * The original signing path: rasterize every page and redraw it into a fresh PDF, drawing
 * the signature onto the target page. Flattens the document (no text layer survives) but
 * handles anything [PdfRenderer] can open — the reliable fallback when overlay can't.
 */
class RasterSigningStrategy @Inject constructor() : SigningStrategy {

    override suspend fun sign(
        source: File,
        output: File,
        signature: Bitmap,
        placement: SignaturePlacement
    ) = withContext(Dispatchers.IO) {
        val pfd = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use {
            PdfRenderer(it).use { renderer ->
                PdfDocument().use { signedPdf ->
                    for (pageIndex in 0 until renderer.pageCount) {
                        coroutineContext.ensureActive()
                        renderer.openPage(pageIndex).use { sourcePage ->
                            val pageBitmap = renderPage(
                                page = sourcePage,
                                targetWidth = sourcePage.width.coerceIn(1, PdfProcessingPolicy.SIGNING_RENDER_MAX_WIDTH)
                            )
                            val pageInfo = PdfDocument.PageInfo.Builder(
                                pageBitmap.width,
                                pageBitmap.height,
                                pageIndex + 1
                            ).create()
                            val outPage = signedPdf.startPage(pageInfo)
                            outPage.canvas.drawColor(Color.WHITE)
                            outPage.canvas.drawBitmap(pageBitmap, 0f, 0f, null)
                            if (pageIndex == placement.pageIndex) {
                                drawSignature(outPage.canvas, signature, placement, pageBitmap.width, pageBitmap.height)
                            }
                            signedPdf.finishPage(outPage)
                            pageBitmap.recycle()
                        }
                    }
                    FileOutputStream(output).use { out -> signedPdf.writeTo(out) }
                }
            }
        }
    }

    private fun renderPage(page: PdfRenderer.Page, targetWidth: Int): Bitmap {
        val size = PdfProcessingPolicy.calculateBoundedBitmapSize(
            pageWidth = page.width,
            pageHeight = page.height,
            targetWidth = targetWidth.coerceAtLeast(1),
            maxPixels = PdfProcessingPolicy.MAX_SIGNING_RENDER_PIXELS
        )
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }

    private fun drawSignature(
        canvas: Canvas,
        signature: Bitmap,
        placement: SignaturePlacement,
        pageWidth: Int,
        pageHeight: Int
    ) {
        val width = pageWidth * placement.widthPercent
        val height = width / signature.width * signature.height
        val left = pageWidth * placement.xPercent
        val top = pageHeight * placement.yPercent
        val dest = Rect(
            left.toInt(),
            top.toInt(),
            (left + width).toInt(),
            (top + height).toInt()
        )
        canvas.drawBitmap(signature, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private inline fun <T> PdfRenderer.use(block: (PdfRenderer) -> T): T =
        try { block(this) } finally { close() }

    private inline fun <T> PdfRenderer.Page.use(block: (PdfRenderer.Page) -> T): T =
        try { block(this) } finally { close() }

    private inline fun <T> PdfDocument.use(block: (PdfDocument) -> T): T =
        try { block(this) } finally { close() }
}
