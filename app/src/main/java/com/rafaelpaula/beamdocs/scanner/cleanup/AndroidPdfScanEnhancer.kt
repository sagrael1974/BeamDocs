package com.rafaelpaula.beamdocs.scanner.cleanup

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPdfScanEnhancer @Inject constructor(
    private val pdfFileManager: PdfFileManager
) : PdfScanEnhancer {

    override suspend fun enhanceScannedPdf(inputPath: String): ScanCleanupResult =
        withContext(Dispatchers.IO) {
            val inputFile = File(inputPath)
            if (!inputFile.exists()) return@withContext failed(ScanCleanupReason.InputOpenFailed)

            val outputFile = pdfFileManager.createDocumentFile(
                "${inputFile.nameWithoutExtension}_cleaned.pdf"
            )

            try {
                ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    renderCleanedPdf(pfd, outputFile)
                }

                val validation = pdfFileManager.validatePdfFile(outputFile.absolutePath)
                if (validation !is PdfValidationResult.Valid) {
                    cleanupPartial(outputFile)
                    return@withContext failed(ScanCleanupReason.ValidationFailed)
                }

                if (!inputFile.delete()) {
                    Timber.d("scan_cleanup_original_delete_deferred")
                }
                ScanCleanupResult.Enhanced(outputFile.absolutePath)
            } catch (e: OutOfMemoryError) {
                cleanupPartial(outputFile)
                Timber.e(e, "scan_cleanup_failed_oom")
                ScanCleanupResult.Failed(ScanCleanupReason.OutOfMemory)
            } catch (e: ScanCleanupException) {
                cleanupPartial(outputFile)
                e.throwable?.let { Timber.e(it, "scan_cleanup_failed_${e.reason.name}") }
                    ?: Timber.d("scan_cleanup_failed_${e.reason.name}")
                when (e.reason) {
                    ScanCleanupReason.PageCountInvalid,
                    ScanCleanupReason.PolicyLimitExceeded,
                    ScanCleanupReason.RenderSizeTooSmall -> ScanCleanupResult.Skipped(e.reason)
                    else -> ScanCleanupResult.Failed(e.reason)
                }
            } catch (e: Exception) {
                cleanupPartial(outputFile)
                Timber.e(e, "scan_cleanup_failed_write")
                ScanCleanupResult.Failed(ScanCleanupReason.WriteFailed)
            }
        }

    private fun renderCleanedPdf(
        pfd: ParcelFileDescriptor,
        outputFile: File
    ) {
        val document = PdfDocument()
        try {
            val renderer = try {
                PdfRenderer(pfd)
            } catch (e: Exception) {
                throw ScanCleanupException(ScanCleanupReason.RendererOpenFailed, e)
            }

            renderer.closeAfterUse { pdfRenderer ->
                if (pdfRenderer.pageCount <= 0) {
                    throw ScanCleanupException(ScanCleanupReason.PageCountInvalid)
                }

                for (index in 0 until pdfRenderer.pageCount) {
                    val page = try {
                        pdfRenderer.openPage(index)
                    } catch (e: Exception) {
                        throw ScanCleanupException(ScanCleanupReason.PageOpenFailed, e)
                    }
                    page.closeAfterUse { renderPage(it, document, index + 1) }
                }
            }

            FileOutputStream(outputFile).use { output ->
                document.writeTo(output)
            }
        } finally {
            document.close()
        }
    }

    private fun renderPage(
        page: PdfRenderer.Page,
        document: PdfDocument,
        pageNumber: Int
    ) {
        val renderSize = ScanCleanupPolicy.renderSizeForPage(page.width, page.height)
            ?: throw ScanCleanupException(ScanCleanupReason.RenderSizeTooSmall)
        if (renderSize.pixelCount > ScanCleanupPolicy.MAX_PIXELS) {
            throw ScanCleanupException(ScanCleanupReason.PolicyLimitExceeded)
        }

        val bitmap = Bitmap.createBitmap(renderSize.width, renderSize.height, Bitmap.Config.ARGB_8888)
        try {
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            applyGentleToneMapping(bitmap)

            val pageInfo = PdfDocument.PageInfo.Builder(
                renderSize.width,
                renderSize.height,
                pageNumber
            ).create()
            val outputPage = document.startPage(pageInfo)
            try {
                outputPage.canvas.drawBitmap(bitmap, 0f, 0f, null)
            } finally {
                document.finishPage(outputPage)
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun applyGentleToneMapping(bitmap: Bitmap) {
        val width = bitmap.width
        val row = IntArray(width)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)
            for (x in row.indices) {
                val pixel = row[x]
                val luminance = (
                    Color.red(pixel) * 0.299f +
                        Color.green(pixel) * 0.587f +
                        Color.blue(pixel) * 0.114f
                    ).toInt()
                val mapped = ScanCleanupPolicy.mapLuminance(luminance)
                row[x] = Color.argb(Color.alpha(pixel), mapped, mapped, mapped)
            }
            bitmap.setPixels(row, 0, width, 0, y, width, 1)
        }
    }

    private fun cleanupPartial(file: File) {
        if (file.exists() && !file.delete()) {
            Timber.d("scan_cleanup_failed_${ScanCleanupReason.TempFileCleanupFailed.name}")
        }
    }

    private fun failed(reason: ScanCleanupReason): ScanCleanupResult.Failed {
        Timber.d("scan_cleanup_failed_${reason.name}")
        return ScanCleanupResult.Failed(reason)
    }

    private inline fun <T> PdfRenderer.closeAfterUse(block: (PdfRenderer) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }

    private inline fun <T> PdfRenderer.Page.closeAfterUse(block: (PdfRenderer.Page) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }

    private class ScanCleanupException(
        val reason: ScanCleanupReason,
        val throwable: Throwable? = null
    ) : Exception(reason.name, throwable)
}
