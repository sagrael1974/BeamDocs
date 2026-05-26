package com.rafaelpaula.beamdocs.core.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OcrManager @Inject constructor() : OcrTextExtractor {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /**
     * Extracts text from all pages of a PDF file.
     * Processes pages sequentially to manage memory usage.
     */
    suspend fun extractText(pdfPath: String): String? =
        extract(pdfPath)?.text?.takeIf { it.isNotBlank() }

    override suspend fun extract(pdfPath: String): OcrExtractionResult? = withContext(Dispatchers.IO) {
        val pdfFile = File(pdfPath)
        if (!pdfFile.exists()) return@withContext null
        if (!PdfProcessingPolicy.isWithinFileSizeLimit(pdfFile.length())) {
            Timber.w("Skipping OCR for oversized PDF file")
            return@withContext null
        }

        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val fullText = StringBuilder()
        var successfulPages = 0
        var failedPages = 0

        try {
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            if (!PdfProcessingPolicy.isWithinPageLimit(renderer.pageCount)) {
                Timber.w("Skipping OCR for unsupported PDF page count: ${renderer.pageCount}")
                return@withContext null
            }

            for (i in 0 until renderer.pageCount) {
                coroutineContext.ensureActive()
                val page = renderer.openPage(i)
                try {
                    val size = calculateOcrBitmapSize(page.width, page.height)
                    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    try {
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        OcrImagePreprocessor.preprocess(bitmap)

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

            OcrExtractionResult(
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

    internal fun calculateOcrBitmapSize(pageWidth: Int, pageHeight: Int): OcrRenderPolicy.BitmapSize =
        OcrRenderPolicy.calculateBitmapSize(pageWidth, pageHeight)

    private companion object {
        private const val MAX_OCR_PAGES = PdfProcessingPolicy.MAX_PDF_PAGES
    }
}
