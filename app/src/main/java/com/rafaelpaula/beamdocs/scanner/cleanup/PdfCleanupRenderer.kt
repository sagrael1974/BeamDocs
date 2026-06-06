package com.rafaelpaula.beamdocs.scanner.cleanup

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import java.io.File
import java.io.FileOutputStream

internal class PdfCleanupRenderer(
    private val policy: CleanupPolicy = CleanupPolicy(),
    private val backgroundNormalizer: BackgroundNormalizer = BackgroundNormalizer(policy),
    private val contrastEnhancer: ContrastEnhancer = ContrastEnhancer(),
    private val qualityGuard: CleanupQualityGuard = CleanupQualityGuard(policy)
) {
    fun renderCleanedPdf(
        renderer: PdfRenderer,
        outputFile: File
    ): CleanupRenderResult {
        if (renderer.pageCount <= 0) {
            return CleanupRenderResult.Skipped(ScanCleanupReason.NoPages)
        }

        val document = PdfDocument()
        return try {
            for (index in 0 until renderer.pageCount) {
                val page = try {
                    renderer.openPage(index)
                } catch (_: Exception) {
                    return CleanupRenderResult.Skipped(ScanCleanupReason.RenderFailed)
                }
                page.closeAfterUse {
                    when (val result = renderPage(it, document, index + 1)) {
                        CleanupRenderResult.Success -> Unit
                        is CleanupRenderResult.Skipped -> return result
                        is CleanupRenderResult.Failed -> return result
                    }
                }
            }
            try {
                FileOutputStream(outputFile).use { output ->
                    document.writeTo(output)
                }
                CleanupRenderResult.Success
            } catch (_: Exception) {
                CleanupRenderResult.Skipped(ScanCleanupReason.WriteFailed)
            }
        } finally {
            document.close()
        }
    }

    private fun renderPage(
        page: PdfRenderer.Page,
        document: PdfDocument,
        pageNumber: Int
    ): CleanupRenderResult {
        val renderSize = policy.renderSizeForPage(page.width, page.height)
            ?: return CleanupRenderResult.Skipped(ScanCleanupReason.BitmapTooLarge)

        val inputBitmap = Bitmap.createBitmap(renderSize.width, renderSize.height, Bitmap.Config.ARGB_8888)
        return try {
            inputBitmap.eraseColor(Color.WHITE)
            page.render(inputBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

            val pixels = IntArray(renderSize.width * renderSize.height)
            inputBitmap.getPixels(pixels, 0, renderSize.width, 0, 0, renderSize.width, renderSize.height)
            val inputLuminance = IntArray(pixels.size) { index -> rgbToLuminance(pixels[index]) }
            val normalized = backgroundNormalizer.normalize(inputLuminance, renderSize.width, renderSize.height)
            val enhanced = contrastEnhancer.enhance(normalized, renderSize.width, renderSize.height)

            when (val guard = qualityGuard.evaluate(inputLuminance, enhanced, renderSize.width, renderSize.height)) {
                CleanupGuardResult.Accepted -> Unit
                is CleanupGuardResult.Rejected -> return CleanupRenderResult.Skipped(guard.reason)
            }

            val outputBitmap = applyLuminanceToPixels(pixels, inputLuminance, enhanced, renderSize.width, renderSize.height)
            try {
                addBitmapPage(document, outputBitmap, renderSize, pageNumber)
            } finally {
                outputBitmap.recycle()
            }
            CleanupRenderResult.Success
        } catch (_: OutOfMemoryError) {
            CleanupRenderResult.Failed(ScanCleanupReason.OutOfMemory)
        } catch (_: Exception) {
            CleanupRenderResult.Skipped(ScanCleanupReason.RenderFailed)
        } finally {
            inputBitmap.recycle()
        }
    }

    private fun applyLuminanceToPixels(
        pixels: IntArray,
        inputLuminance: IntArray,
        outputLuminance: IntArray,
        width: Int,
        height: Int
    ): Bitmap {
        val outputPixels = IntArray(pixels.size)
        for (index in pixels.indices) {
            val pixel = pixels[index]
            val alpha = Color.alpha(pixel)
            val sourceLuminance = inputLuminance[index].coerceAtLeast(1)
            val targetLuminance = outputLuminance[index].coerceLuminance()
            val ratio = (targetLuminance / sourceLuminance.toFloat()).coerceIn(0f, MAX_COLOR_SCALE)
            outputPixels[index] = Color.argb(
                alpha,
                (Color.red(pixel) * ratio).toInt().coerceLuminance(),
                (Color.green(pixel) * ratio).toInt().coerceLuminance(),
                (Color.blue(pixel) * ratio).toInt().coerceLuminance()
            )
        }
        return Bitmap.createBitmap(outputPixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun addBitmapPage(
        document: PdfDocument,
        bitmap: Bitmap,
        renderSize: ScanRenderSize,
        pageNumber: Int
    ) {
        val pageInfo = PdfDocument.PageInfo.Builder(
            renderSize.width,
            renderSize.height,
            pageNumber
        ).create()
        val outputPage = document.startPage(pageInfo)
        try {
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            outputPage.canvas.drawColor(Color.WHITE)
            outputPage.canvas.drawBitmap(bitmap, 0f, 0f, paint)
        } finally {
            document.finishPage(outputPage)
        }
    }

    private inline fun <T> PdfRenderer.Page.closeAfterUse(block: (PdfRenderer.Page) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }

    private companion object {
        const val MAX_COLOR_SCALE = 1.45f
    }
}

internal sealed interface CleanupRenderResult {
    data object Success : CleanupRenderResult
    data class Skipped(val reason: ScanCleanupReason) : CleanupRenderResult
    data class Failed(val reason: ScanCleanupReason) : CleanupRenderResult
}
