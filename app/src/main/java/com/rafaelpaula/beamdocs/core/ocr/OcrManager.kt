package com.rafaelpaula.beamdocs.core.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.annotation.RequiresApi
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

    override suspend fun extract(
        pdfPath: String,
        observer: OcrExtractionObserver
    ): OcrExtractionResult? = withContext(Dispatchers.IO) {
        val pdfFile = File(pdfPath)
        if (!pdfFile.exists()) {
            observer.record(OcrExtractionEvent(stage = OcrExtractionStage.PDF_OPEN_FAILED))
            return@withContext null
        }
        if (!PdfProcessingPolicy.isWithinFileSizeLimit(pdfFile.length())) {
            observer.record(OcrExtractionEvent(stage = OcrExtractionStage.PDF_REJECTED_FILE_SIZE))
            Timber.w("Skipping OCR for oversized PDF file")
            return@withContext null
        }

        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val fullText = StringBuilder()
        val blocks = mutableListOf<OcrExtractedTextBlock>()
        var successfulPages = 0
        var failedPages = 0

        try {
            observer.record(OcrExtractionEvent(stage = OcrExtractionStage.PDF_OPEN_STARTED))
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            if (!PdfProcessingPolicy.isWithinPageLimit(renderer.pageCount)) {
                observer.record(
                    OcrExtractionEvent(
                        stage = OcrExtractionStage.PDF_REJECTED_PAGE_COUNT,
                        pageCount = renderer.pageCount
                    )
                )
                Timber.w("Skipping OCR for unsupported PDF page count: ${renderer.pageCount}")
                return@withContext null
            }

            extractNativePdfTextIfUsable(renderer)?.let { return@withContext it }

            for (i in 0 until renderer.pageCount) {
                coroutineContext.ensureActive()
                val page = renderer.openPage(i)
                try {
                    val size = calculateOcrBitmapSize(page.width, page.height)
                    observer.record(
                        OcrExtractionEvent(
                            stage = OcrExtractionStage.PAGE_RENDER_STARTED,
                            pageIndex = i,
                            pageCount = renderer.pageCount,
                            width = size.width,
                            height = size.height
                        )
                    )
                    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    try {
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        observer.record(
                            OcrExtractionEvent(
                                stage = OcrExtractionStage.PAGE_RENDER_DONE,
                                pageIndex = i,
                                pageCount = renderer.pageCount,
                                width = size.width,
                                height = size.height
                            )
                        )
                        observer.record(
                            OcrExtractionEvent(
                                stage = OcrExtractionStage.PAGE_PREPROCESS_STARTED,
                                pageIndex = i,
                                pageCount = renderer.pageCount
                            )
                        )
                        OcrImagePreprocessor.preprocess(bitmap)
                        observer.record(
                            OcrExtractionEvent(
                                stage = OcrExtractionStage.PAGE_PREPROCESS_DONE,
                                pageIndex = i,
                                pageCount = renderer.pageCount
                            )
                        )

                        val image = InputImage.fromBitmap(bitmap, 0)
                        observer.record(
                            OcrExtractionEvent(
                                stage = OcrExtractionStage.PAGE_RECOGNITION_STARTED,
                                pageIndex = i,
                                pageCount = renderer.pageCount
                            )
                        )
                        val result = recognizer.process(image).await()
                        observer.record(
                            OcrExtractionEvent(
                                stage = OcrExtractionStage.PAGE_RECOGNITION_DONE,
                                pageIndex = i,
                                pageCount = renderer.pageCount
                            )
                        )
                        fullText.append(result.text).append("\n\n")
                        result.textBlocks.forEachIndexed { blockIndex, block ->
                            val lines = block.lines.mapIndexedNotNull { lineIndex, line ->
                                line.text
                                    .takeIf { it.isNotBlank() }
                                    ?.let {
                                        OcrExtractedTextLine(
                                            text = it,
                                            pageIndex = i,
                                            blockIndex = blockIndex,
                                            lineIndex = lineIndex
                                        )
                                    }
                            }
                            if (lines.isNotEmpty()) {
                                blocks += OcrExtractedTextBlock(
                                    pageIndex = i,
                                    blockIndex = blockIndex,
                                    lines = lines
                                )
                            }
                        }
                        successfulPages++
                    } finally {
                        bitmap.recycle()
                    }
                } catch (e: Exception) {
                    failedPages++
                    observer.record(
                        OcrExtractionEvent(
                            stage = OcrExtractionStage.PAGE_FAILED,
                            pageIndex = i,
                            pageCount = renderer.pageCount
                        )
                    )
                    Timber.e(e, "OCR failed on page $i")
                } finally {
                    page.close()
                }
            }

            observer.record(
                OcrExtractionEvent(
                    stage = OcrExtractionStage.EXTRACTION_DONE,
                    pageCount = renderer.pageCount,
                    successfulPages = successfulPages,
                    failedPages = failedPages
                )
            )
            OcrExtractionResult(
                text = fullText.toString().trim(),
                pageCount = renderer.pageCount,
                successfulPages = successfulPages,
                failedPages = failedPages,
                blocks = blocks
            )
        } catch (e: Exception) {
            observer.record(OcrExtractionEvent(stage = OcrExtractionStage.PDF_OPEN_FAILED))
            Timber.e(e, "Failed to extract text from PDF")
            null
        } finally {
            renderer?.close()
            pfd?.close()
        }
    }

    internal fun calculateOcrBitmapSize(pageWidth: Int, pageHeight: Int): OcrRenderPolicy.BitmapSize =
        OcrRenderPolicy.calculateBitmapSize(pageWidth, pageHeight)

    private fun extractNativePdfTextIfUsable(renderer: PdfRenderer): OcrExtractionResult? {
        if (Build.VERSION.SDK_INT < NATIVE_PDF_TEXT_API) return null

        return runCatching { extractNativePdfText(renderer) }
            .onFailure { Timber.d(it, "Native PDF text extraction unavailable; falling back to OCR") }
            .getOrNull()
    }

    @RequiresApi(NATIVE_PDF_TEXT_API)
    private fun extractNativePdfText(renderer: PdfRenderer): OcrExtractionResult? {
        val pageTexts = mutableListOf<String>()
        val blocks = mutableListOf<OcrExtractedTextBlock>()

        for (pageIndex in 0 until renderer.pageCount) {
            renderer.openPage(pageIndex).use { page ->
                val contents = page.textContents
                    .mapNotNull { it.text.trim().takeIf(String::isNotBlank) }
                val pageText = contents.joinToString("\n").trim()
                pageTexts += pageText

                contents.forEachIndexed { blockIndex, blockText ->
                    val lines = blockText.lines()
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .mapIndexed { lineIndex, lineText ->
                            OcrExtractedTextLine(
                                text = lineText,
                                pageIndex = pageIndex,
                                blockIndex = blockIndex,
                                lineIndex = lineIndex
                            )
                        }
                    if (lines.isNotEmpty()) {
                        blocks += OcrExtractedTextBlock(
                            pageIndex = pageIndex,
                            blockIndex = blockIndex,
                            lines = lines
                        )
                    }
                }
            }
        }

        if (!NativePdfTextPolicy.isUsable(pageTexts)) return null

        return OcrExtractionResult(
            text = pageTexts.joinToString("\n\n").trim(),
            pageCount = renderer.pageCount,
            successfulPages = renderer.pageCount,
            failedPages = 0,
            blocks = blocks,
            source = OcrExtractionSource.NATIVE_PDF_TEXT
        )
    }

    private companion object {
        private const val NATIVE_PDF_TEXT_API = 35
    }
}
