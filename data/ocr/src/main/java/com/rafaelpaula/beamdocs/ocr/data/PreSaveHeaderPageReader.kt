package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognizer
import com.rafaelpaula.beamdocs.core.file.usePage
import com.rafaelpaula.beamdocs.core.file.usePdfRenderer
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import java.io.File

/**
 * The pre-save header read: renders the header band of the first page and recognises it, returning
 * an extraction in page-relative coordinates, or null when the PDF has no page.
 *
 * The one implementation of this step. [AndroidPreSaveHeaderRecognizer] and the image miss probe
 * both call it, so a measurement cannot drift from what production reads. The caller owns the
 * dispatcher; this does blocking file and render work.
 */
internal object PreSaveHeaderPageReader {

    suspend fun read(pdfFile: File, recognizer: TextRecognizer): OcrExtractionResult? =
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).usePdfRenderer { renderer ->
                if (renderer.pageCount <= 0) return@usePdfRenderer null
                currentCoroutineContext().ensureActive()
                renderer.openPage(0).usePage { page ->
                    val spec = PreSaveHeaderRenderPolicy.calculate(page.width, page.height)
                    val bitmap = renderHeader(page, spec)
                    try {
                        currentCoroutineContext().ensureActive()
                        val text = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
                        PreSaveHeaderPageFrame.extraction(
                            text = text.text,
                            cropBlocks = MlKitTextBlockMapper.toExtractedBlocks(text, PreSaveHeaderPageFrame.PAGE_INDEX),
                            spec = spec,
                            pageWidth = page.width,
                            pageHeight = page.height
                        )
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
        }

    private fun renderHeader(
        page: PdfRenderer.Page,
        spec: PreSaveHeaderRenderPolicy.RenderSpec
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(spec.width, spec.height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.WHITE)
        val matrix = Matrix().apply {
            postScale(spec.scale, spec.scale)
            postTranslate(-spec.sourceClip.left * spec.scale, -spec.sourceClip.top * spec.scale)
        }
        val destination = Rect(0, 0, spec.width, spec.height)
        page.render(bitmap, destination, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }
}
