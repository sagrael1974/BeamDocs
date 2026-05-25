package com.rafaelpaula.beamdocs.core.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OcrManager @Inject constructor() {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    data class ExtractionResult(
        val text: String,
        val pageCount: Int,
        val successfulPages: Int,
        val failedPages: Int
    ) {
        val hasText: Boolean = text.isNotBlank()
    }

    /**
     * Extracts text from all pages of a PDF file.
     * Processes pages sequentially to manage memory usage.
     */
    suspend fun extractText(pdfPath: String): String? =
        extract(pdfPath)?.text?.takeIf { it.isNotBlank() }

    suspend fun extract(pdfPath: String): ExtractionResult? = withContext(Dispatchers.IO) {
        val pdfFile = File(pdfPath)
        if (!pdfFile.exists()) return@withContext null

        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val fullText = StringBuilder()
        var successfulPages = 0
        var failedPages = 0

        try {
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            if (renderer.pageCount > MAX_OCR_PAGES) {
                Timber.w("Skipping OCR for oversized PDF: ${renderer.pageCount} pages")
                return@withContext null
            }

            for (i in 0 until renderer.pageCount) {
                val page = renderer.openPage(i)
                try {
                    val size = calculateOcrBitmapSize(page.width, page.height)
                    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    try {
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        preprocessForTextRecognition(bitmap)

                        val image = InputImage.fromBitmap(bitmap, 0)
                        val result = recognizer.process(image).await()
                        fullText.append(result.text).append("\n\n")
                        successfulPages++
                    } finally {
                        bitmap.recycle()
                    }
                } catch (e: Exception) {
                    failedPages++
                    Timber.e(e, "OCR failed on page $i")
                } finally {
                    page.close()
                }
            }

            ExtractionResult(
                text = fullText.toString().trim(),
                pageCount = renderer.pageCount,
                successfulPages = successfulPages,
                failedPages = failedPages
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed to extract text from PDF")
            null
        } finally {
            renderer?.close()
            pfd?.close()
        }
    }

    internal data class BitmapSize(val width: Int, val height: Int)

    internal fun calculateOcrBitmapSize(pageWidth: Int, pageHeight: Int): BitmapSize {
        val safeWidth = pageWidth.coerceAtLeast(1)
        val safeHeight = pageHeight.coerceAtLeast(1)
        val longEdge = maxOf(safeWidth, safeHeight)
        val targetLongEdge = if (longEdge < LOW_RES_PAGE_EDGE) {
            MIN_OCR_LONG_EDGE
        } else {
            TARGET_OCR_LONG_EDGE
        }
        val scaleByLongEdge = targetLongEdge.toFloat() / longEdge
        val rawWidth = (safeWidth * scaleByLongEdge).toInt().coerceAtLeast(1)
        val rawHeight = (safeHeight * scaleByLongEdge).toInt().coerceAtLeast(1)
        val rawPixels = rawWidth.toLong() * rawHeight.toLong()

        if (rawPixels <= MAX_OCR_PIXELS) {
            return BitmapSize(rawWidth, rawHeight)
        }

        val memoryScale = kotlin.math.sqrt(MAX_OCR_PIXELS.toDouble() / rawPixels.toDouble()).toFloat()
        return BitmapSize(
            width = (rawWidth * memoryScale).toInt().coerceAtLeast(1),
            height = (rawHeight * memoryScale).toInt().coerceAtLeast(1)
        )
    }

    private fun preprocessForTextRecognition(bitmap: Bitmap) {
        val width = bitmap.width
        val height = bitmap.height
        val row = IntArray(width)

        for (y in 0 until height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                val pixel = row[x]
                val alpha = Color.alpha(pixel)
                val gray = (
                    Color.red(pixel) * RED_LUMA +
                        Color.green(pixel) * GREEN_LUMA +
                        Color.blue(pixel) * BLUE_LUMA
                    ).toInt()
                val contrasted = (((gray - MID_GRAY) * OCR_CONTRAST) + MID_GRAY)
                    .toInt()
                    .coerceIn(0, 255)
                row[x] = Color.argb(alpha, contrasted, contrasted, contrasted)
            }
            bitmap.setPixels(row, 0, width, 0, y, width, 1)
        }
    }

    private companion object {
        private const val LOW_RES_PAGE_EDGE = 1_000
        private const val MIN_OCR_LONG_EDGE = 1_800
        private const val TARGET_OCR_LONG_EDGE = 2_200
        private const val MAX_OCR_PIXELS = 5_000_000L
        private const val MAX_OCR_PAGES = 30
        private const val MID_GRAY = 128
        private const val OCR_CONTRAST = 1.18f
        private const val RED_LUMA = 0.299f
        private const val GREEN_LUMA = 0.587f
        private const val BLUE_LUMA = 0.114f
    }
}
