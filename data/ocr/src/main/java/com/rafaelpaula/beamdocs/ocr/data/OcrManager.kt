package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.annotation.RequiresApi
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionEvent
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionObserver
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionStage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageQuality
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityBand
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityScorer
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriagePolicy
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriageReport
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OcrManager @Inject constructor(
    private val privacyLogger: PrivacyLogger
) : OcrTextExtractor {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val retryPolicy = OcrRetryPolicy()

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
            privacyLogger.warn(SafeErrorCode.of("ocr_pdf_rejected_file_size"))
            return@withContext null
        }

        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val fullText = StringBuilder()
        val blocks = mutableListOf<OcrExtractedTextBlock>()
        val pageQuality = mutableListOf<OcrPageQuality>()
        var sourceReport: OcrSourceTriageReport? = null
        var successfulPages = 0
        var failedPages = 0

        try {
            observer.record(OcrExtractionEvent(stage = OcrExtractionStage.PDF_OPEN_STARTED))
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)

            val nativeResult = extractNativePdfTextIfUsable(renderer, observer)
            sourceReport = nativeResult.report
            nativeResult.result?.let { return@withContext it }

            // Bitmap OCR renders and recognizes each page, so a long document is
            // capped to its first MAX_OCR_PAGES pages instead of being rejected.
            // The page text usually needed to name, categorize and find a document
            // lives at its head; the remaining pages are reported as not covered.
            val documentPageCount = renderer.pageCount
            val pagesToOcr = minOf(documentPageCount, PdfProcessingPolicy.MAX_OCR_PAGES)
            if (pagesToOcr < documentPageCount) {
                privacyLogger.debug(
                    SafeErrorCode.of("ocr_pdf_head_only"),
                    PrivacyMetadata.of(
                        "documentPageCount" to PrivacySafeString.count(documentPageCount),
                        "ocrPageCount" to PrivacySafeString.count(pagesToOcr)
                    )
                )
            }

            for (i in 0 until pagesToOcr) {
                coroutineContext.ensureActive()
                val page = renderer.openPage(i)
                try {
                    val finalPage = runBitmapOcrWithOptionalHighResRetry(
                        page = page,
                        pageIndex = i,
                        pageCount = renderer.pageCount,
                        observer = observer
                    )

                    fullText.append(finalPage.text).append("\n\n")
                    blocks += finalPage.blocks
                    pageQuality += finalPage.quality
                    successfulPages++
                } catch (e: Exception) {
                    failedPages++
                    observer.record(
                        OcrExtractionEvent(
                            stage = OcrExtractionStage.PAGE_FAILED,
                            pageIndex = i,
                            pageCount = renderer.pageCount
                        )
                    )
                    privacyLogger.warn(
                        SafeErrorCode.of("ocr_page_failed"),
                        PrivacyMetadata.of("pageIndex" to PrivacySafeString.count(i))
                    )
                } finally {
                    page.close()
                }
            }

            observer.record(
                OcrExtractionEvent(
                    stage = OcrExtractionStage.EXTRACTION_DONE,
                    pageCount = pagesToOcr,
                    successfulPages = successfulPages,
                    failedPages = failedPages
                )
            )
            OcrExtractionResult(
                text = fullText.toString().trim(),
                pageCount = pagesToOcr,
                successfulPages = successfulPages,
                failedPages = failedPages,
                documentPageCount = documentPageCount,
                blocks = blocks,
                source = OcrExtractionSource.OCR,
                sourceReport = sourceReport ?: OcrSourceTriagePolicy.nativeUnavailable(pagesToOcr),
                qualitySummary = OcrQualityScorer.summarize(pageQuality)
            )
        } catch (e: Exception) {
            observer.record(OcrExtractionEvent(stage = OcrExtractionStage.PDF_OPEN_FAILED))
            privacyLogger.error(SafeErrorCode.of("ocr_pdf_open_or_render_failed"))
            null
        } finally {
            renderer?.close()
            pfd?.close()
        }
    }

    internal fun calculateOcrBitmapSize(pageWidth: Int, pageHeight: Int): OcrRenderPolicy.BitmapSize =
        OcrRenderPolicy.calculateBitmapSize(pageWidth, pageHeight)

    internal fun calculateOcrBitmapSize(
        pageWidth: Int,
        pageHeight: Int,
        mode: OcrRenderMode
    ): OcrRenderPolicy.BitmapSize =
        OcrRenderPolicy.calculateBitmapSize(pageWidth, pageHeight, mode)

    private fun extractNativePdfTextIfUsable(
        renderer: PdfRenderer,
        observer: OcrExtractionObserver
    ): NativePdfTextTriageResult {
        if (Build.VERSION.SDK_INT < NATIVE_PDF_TEXT_API) {
            val report = OcrSourceTriagePolicy.nativeUnavailable(renderer.pageCount)
            observer.record(report.toExtractionEvent(renderer.pageCount))
            return NativePdfTextTriageResult(result = null, report = report)
        }

        return runCatching { extractNativePdfText(renderer) }
            .map { result ->
                observer.record(result.report.toExtractionEvent(renderer.pageCount))
                result
            }
            .getOrElse {
                privacyLogger.debug(SafeErrorCode.of("ocr_native_pdf_text_unavailable"))
                val report = OcrSourceTriagePolicy.nativeExtractionFailed(renderer.pageCount)
                observer.record(report.toExtractionEvent(renderer.pageCount))
                NativePdfTextTriageResult(result = null, report = report)
            }
    }

    @RequiresApi(NATIVE_PDF_TEXT_API)
    private fun extractNativePdfText(renderer: PdfRenderer): NativePdfTextTriageResult {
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

        val report = OcrSourceTriagePolicy.evaluateNativeText(pageTexts)
        if (report.selectedSource != OcrExtractionSource.NATIVE_PDF_TEXT) {
            return NativePdfTextTriageResult(result = null, report = report)
        }

        return NativePdfTextTriageResult(
            result = OcrExtractionResult(
                text = pageTexts.joinToString("\n\n").trim(),
                pageCount = renderer.pageCount,
                successfulPages = renderer.pageCount,
                failedPages = 0,
                blocks = blocks,
                source = OcrExtractionSource.NATIVE_PDF_TEXT,
                sourceReport = report,
                qualitySummary = OcrQualityScorer.summarize(
                    pageTexts.mapIndexed { pageIndex, pageText ->
                        val pageBlocks = blocks.filter { it.pageIndex == pageIndex }
                        OcrQualityScorer.scorePage(
                            pageIndex = pageIndex,
                            source = OcrExtractionSource.NATIVE_PDF_TEXT,
                            text = pageText,
                            blockCount = pageBlocks.size,
                            lineCount = pageBlocks.sumOf { it.lines.size },
                            usedPreprocessFallback = false
                        )
                    }
                )
            ),
            report = report
        )
    }

    private suspend fun recognizePage(
        bitmap: Bitmap,
        pageIndex: Int,
        pageCount: Int,
        usedPreprocessFallback: Boolean,
        observer: OcrExtractionObserver
    ): RecognizedOcrPage {
        val image = InputImage.fromBitmap(bitmap, 0)
        observer.record(
            OcrExtractionEvent(
                stage = OcrExtractionStage.PAGE_RECOGNITION_STARTED,
                pageIndex = pageIndex,
                pageCount = pageCount
            )
        )
        val result = recognizer.process(image).await()
        observer.record(
            OcrExtractionEvent(
                stage = OcrExtractionStage.PAGE_RECOGNITION_DONE,
                pageIndex = pageIndex,
                pageCount = pageCount
            )
        )

        val blocks = result.toExtractedBlocks(pageIndex)
        val quality = OcrQualityScorer.scorePage(
            pageIndex = pageIndex,
            source = OcrExtractionSource.OCR,
            text = result.text,
            blockCount = blocks.size,
            lineCount = blocks.sumOf { it.lines.size },
            usedPreprocessFallback = usedPreprocessFallback
        )
        return RecognizedOcrPage(
            text = result.text,
            blocks = blocks,
            quality = quality
        )
    }

    private suspend fun runBitmapOcrWithOptionalHighResRetry(
        page: PdfRenderer.Page,
        pageIndex: Int,
        pageCount: Int,
        observer: OcrExtractionObserver
    ): RecognizedOcrPage {
        val baselineSize = calculateOcrBitmapSize(
            pageWidth = page.width,
            pageHeight = page.height,
            mode = OcrRenderMode.BASELINE
        )
        val baselinePage = renderAndRecognizePage(
            page = page,
            pageIndex = pageIndex,
            pageCount = pageCount,
            size = baselineSize,
            observer = observer
        )

        if (!retryPolicy.shouldRetryForBand(baselinePage.quality.band)) {
            return baselinePage
        }

        val highResSize = calculateOcrBitmapSize(
            pageWidth = page.width,
            pageHeight = page.height,
            mode = OcrRenderMode.HIGH_RES_RETRY
        )
        if (!retryPolicy.isMeaningfullyLarger(baseline = baselineSize, highRes = highResSize)) {
            return baselinePage
        }

        val highResPage = runCatching {
            renderAndRecognizePage(
                page = page,
                pageIndex = pageIndex,
                pageCount = pageCount,
                size = highResSize,
                observer = observer
            )
        }.getOrElse {
            privacyLogger.debug(SafeErrorCode.of("ocr_high_res_retry_failed"))
            return baselinePage
        }

        return if (
            retryPolicy.shouldUseRetryResult(
                baselineScore = baselinePage.quality.score,
                retryScore = highResPage.quality.score
            )
        ) {
            highResPage
        } else {
            baselinePage
        }
    }

    private suspend fun renderAndRecognizePage(
        page: PdfRenderer.Page,
        pageIndex: Int,
        pageCount: Int,
        size: OcrRenderPolicy.BitmapSize,
        observer: OcrExtractionObserver
    ): RecognizedOcrPage {
        observer.record(
            OcrExtractionEvent(
                stage = OcrExtractionStage.PAGE_RENDER_STARTED,
                pageIndex = pageIndex,
                pageCount = pageCount,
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
                    pageIndex = pageIndex,
                    pageCount = pageCount,
                    width = size.width,
                    height = size.height
                )
            )
            return recognizeWithOptionalPreprocessFallback(
                bitmap = bitmap,
                pageIndex = pageIndex,
                pageCount = pageCount,
                observer = observer
            )
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun recognizeWithOptionalPreprocessFallback(
        bitmap: Bitmap,
        pageIndex: Int,
        pageCount: Int,
        observer: OcrExtractionObserver
    ): RecognizedOcrPage {
        val baselinePage = recognizePage(
            bitmap = bitmap,
            pageIndex = pageIndex,
            pageCount = pageCount,
            usedPreprocessFallback = false,
            observer = observer
        )
        if (baselinePage.quality.band != OcrQualityBand.LOW) {
            return baselinePage
        }

        observer.record(
            OcrExtractionEvent(
                stage = OcrExtractionStage.PAGE_PREPROCESS_STARTED,
                pageIndex = pageIndex,
                pageCount = pageCount
            )
        )
        OcrImagePreprocessor.preprocess(bitmap)
        observer.record(
            OcrExtractionEvent(
                stage = OcrExtractionStage.PAGE_PREPROCESS_DONE,
                pageIndex = pageIndex,
                pageCount = pageCount
            )
        )
        val fallbackPage = recognizePage(
            bitmap = bitmap,
            pageIndex = pageIndex,
            pageCount = pageCount,
            usedPreprocessFallback = true,
            observer = observer
        )
        return if (fallbackPage.quality.score >= baselinePage.quality.score) {
            fallbackPage
        } else {
            baselinePage
        }
    }

    private fun Text.toExtractedBlocks(pageIndex: Int): List<OcrExtractedTextBlock> =
        textBlocks.mapIndexedNotNull { blockIndex, block ->
            val lines = block.lines.mapIndexedNotNull { lineIndex, line ->
                line.text
                    .takeIf { it.isNotBlank() }
                    ?.let {
                        OcrExtractedTextLine(
                            text = it,
                            pageIndex = pageIndex,
                            blockIndex = blockIndex,
                            lineIndex = lineIndex
                        )
                    }
            }
            if (lines.isEmpty()) {
                null
            } else {
                OcrExtractedTextBlock(
                    pageIndex = pageIndex,
                    blockIndex = blockIndex,
                    lines = lines
                )
            }
        }

    private data class RecognizedOcrPage(
        val text: String,
        val blocks: List<OcrExtractedTextBlock>,
        val quality: OcrPageQuality
    )

    private fun OcrSourceTriageReport.toExtractionEvent(pageCount: Int): OcrExtractionEvent =
        OcrExtractionEvent(
            stage = OcrExtractionStage.SOURCE_TRIAGE_DONE,
            pageCount = pageCount,
            selectedSource = selectedSource.name,
            fallbackReason = fallbackReason?.name,
            nativeTextAttempted = nativeTextAttempted,
            nativeTextPages = pageDecisions.count { it.selectedSource == OcrExtractionSource.NATIVE_PDF_TEXT },
            ocrPages = pageDecisions.count { it.selectedSource == OcrExtractionSource.OCR }
        )

    private data class NativePdfTextTriageResult(
        val result: OcrExtractionResult?,
        val report: OcrSourceTriageReport
    )

    private companion object {
        private const val NATIVE_PDF_TEXT_API = 35
    }
}
