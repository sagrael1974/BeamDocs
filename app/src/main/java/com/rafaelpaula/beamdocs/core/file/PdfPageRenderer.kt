package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object PdfPageRenderer {
    private val privacyLogger = PrivacyLogger()

    suspend fun renderFirstPage(
        pdfPath: String,
        targetWidth: Int = 1200,
        documentStore: SecureDocumentStore? = null
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val render: (File) -> Bitmap? = { pdfFile ->
                    val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    pfd.use {
                        PdfRenderer(it).use { renderer ->
                            if (renderer.pageCount == 0) null else renderer.openPage(0).use { page ->
                                renderPage(page, targetWidth)
                            }
                        }
                    }
                }
                if (documentStore != null) {
                    documentStore.withReadablePdf(pdfPath, ReadablePdfPurpose.PREVIEW_RENDER, render)
                } else {
                    render(File(pdfPath))
                }
            }.onFailure {
                privacyLogger.error(SafeErrorCode.of("pdf_first_page_render_failed"))
            }.getOrNull()
        }

    private fun renderPage(page: PdfRenderer.Page, targetWidth: Int): Bitmap {
        val width = targetWidth.coerceAtLeast(1)
        val height = (width.toFloat() / page.width * page.height).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }

    private inline fun <T> PdfRenderer.use(block: (PdfRenderer) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }

    private inline fun <T> PdfRenderer.Page.use(block: (PdfRenderer.Page) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }
}
