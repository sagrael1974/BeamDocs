package com.rafaelpaula.beamdocs.core.ocr

import android.graphics.Bitmap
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

    /**
     * Extracts text from all pages of a PDF file.
     * Processes pages sequentially to manage memory usage.
     */
    suspend fun extractText(pdfPath: String): String? = withContext(Dispatchers.IO) {
        val pdfFile = File(pdfPath)
        if (!pdfFile.exists()) return@withContext null

        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val fullText = StringBuilder()

        try {
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)

            for (i in 0 until renderer.pageCount) {
                val page = renderer.openPage(i)
                
                // Limit bitmap size for OCR (approx 1200px width/height)
                val scale = 1200f / maxOf(page.width, page.height).coerceAtLeast(1)
                val width = (page.width * scale).toInt().coerceAtLeast(1)
                val height = (page.height * scale).toInt().coerceAtLeast(1)
                
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                
                val image = InputImage.fromBitmap(bitmap, 0)
                try {
                    val result = recognizer.process(image).await()
                    fullText.append(result.text).append("\n\n")
                } catch (e: Exception) {
                    Timber.e(e, "OCR failed on page $i of $pdfPath")
                } finally {
                    page.close()
                    bitmap.recycle()
                }
            }
            
            fullText.toString().trim().takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            Timber.e(e, "Failed to extract text from PDF: $pdfPath")
            null
        } finally {
            renderer?.close()
            pfd?.close()
        }
    }
}
