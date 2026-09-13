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
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionEvent
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionObserver
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionStage
import com.rafaelpaula.beamdocs.core.ocr.OcrPagePlanner
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityBand
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityScorer
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriagePolicy
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriageReport
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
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

        try {
            observer.record(OcrExtractionEvent(stage = OcrExtractionStage.PDF_OPEN_STARTED))
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val openRenderer = PdfRenderer(pfd).also { renderer = it }
            val pageCount = openRenderer.pageCount

            val nativeRead = readNativePages(openRenderer)
            observer.record(nativeRead.report.toExtractionEvent(pageCount))

            // Pages needing bitmap OCR share a budget of MAX_OCR_PAGES distinct pages, taken in
            // document order. Native pages never use it, and pages past it are reported as skipped
            // instead of failing or truncating the document.
            val plan = OcrPagePlanner.plan(
                report = nativeRead.report,
                pageCount = pageCount,
                bitmapOcrBudget = PdfProcessingPolicy.MAX_OCR_PAGES
            )
            val result = OcrPageAssembler.assemble(
                plan = plan,
                nativePages = nativeRead.pages,
                recognize = { pageIndex ->
                    openRenderer.openPage(pageIndex).use { page ->
                        runBitmapOcrWithOptionalHighResRetry(
                            page = page,
                            pageIndex = pageIndex,
                            pageCount = pageCount,
                            observer = observer
                        )
                    }
                },
                onPageFailed = { pageIndex ->
                    recordPageFailure(pageIndex, pageCount, observer, SafeErrorCode.of("ocr_page_failed"))
                },
                onReplacementRejected = { pageIndex ->
                    recordPageFailure(
                        pageIndex,
                        pageCount,
                        observer,
                        SafeErrorCode.of("ocr_encoding_suspect_replacement_rejected")
                    )
                }
            )
            recordExtractionDone(result.coverage, observer)
            result
        } catch (cancellation: CancellationException) {
            throw cancellation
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

    private suspend fun readNativePages(renderer: PdfRenderer): NativePageRead {
        if (Build.VERSION.SDK_INT < NATIVE_PDF_TEXT_API) {
            return NativePageRead(
                report = OcrSourceTriagePolicy.nativeUnavailable(renderer.pageCount),
                pages = emptyList()
            )
        }

        return runCatching { extractNativePageTexts(renderer) }
            .map { pages ->
                NativePageRead(
                    report = OcrSourceTriagePolicy.evaluateNativeText(pages.map { it.text }),
                    pages = pages
                )
            }
            .getOrElse { error ->
                if (error is CancellationException) throw error
                privacyLogger.debug(SafeErrorCode.of("ocr_native_pdf_text_unavailable"))
                NativePageRead(
                    report = OcrSourceTriagePolicy.nativeExtractionFailed(renderer.pageCount),
                    pages = emptyList()
                )
            }
    }

    @RequiresApi(NATIVE_PDF_TEXT_API)
    private suspend fun extractNativePageTexts(renderer: PdfRenderer): List<OcrNativePageText> =
        (0 until renderer.pageCount).map { pageIndex ->
            currentCoroutineContext().ensureActive()
            renderer.openPage(pageIndex).use { page ->
                val contents = page.textContents
                    .mapNotNull { it.text.trim().takeIf(String::isNotBlank) }
                val blocks = contents.mapIndexedNotNull { blockIndex, blockText ->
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
                    if (lines.isEmpty()) {
                        null
                    } else {
                        OcrExtractedTextBlock(pageIndex = pageIndex, blockIndex = blockIndex, lines = lines)
                    }
                }
                OcrNativePageText(text = contents.joinToString("\n").trim(), blocks = blocks)
            }
        }

    private fun recordPageFailure(
        pageIndex: Int,
        pageCount: Int,
        observer: OcrExtractionObserver,
        code: SafeErrorCode
    ) {
        observer.record(
            OcrExtractionEvent(
                stage = OcrExtractionStage.PAGE_FAILED,
                pageIndex = pageIndex,
                pageCount = pageCount
            )
        )
        privacyLogger.warn(
            code,
            PrivacyMetadata.of("pageIndex" to PrivacySafeString.count(pageIndex))
        )
    }

    private fun recordExtractionDone(coverage: OcrExtractionCoverage, observer: OcrExtractionObserver) {
        val failedPages = coverage.failedPageIndices.size
        val skippedPages = coverage.skippedPageIndices.size
        if (skippedPages > 0) {
            privacyLogger.debug(
                SafeErrorCode.of("ocr_bitmap_page_budget_exhausted"),
                PrivacyMetadata.of(
                    "documentPageCount" to PrivacySafeString.count(coverage.totalPages),
                    "ocrPageCount" to PrivacySafeString.count(coverage.bitmapOcrAttemptedPageCount),
                    "skippedPageCount" to PrivacySafeString.count(skippedPages)
                )
            )
        }
        observer.record(
            OcrExtractionEvent(
                stage = OcrExtractionStage.EXTRACTION_DONE,
                pageCount = coverage.totalPages,
                successfulPages = coverage.totalPages - failedPages - skippedPages,
                failedPages = failedPages,
                skippedPages = skippedPages
            )
        )
    }

    private suspend fun recognizePage(
        bitmap: Bitmap,
        pageIndex: Int,
        pageCount: Int,
        usedPreprocessFallback: Boolean,
        observer: OcrExtractionObserver
    ): OcrRecognizedPage {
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
        return OcrRecognizedPage(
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
    ): OcrRecognizedPage {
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
        }.getOrElse { error ->
            if (error is CancellationException) throw error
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
    ): OcrRecognizedPage {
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
    ): OcrRecognizedPage {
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

    private fun OcrSourceTriageReport.toExtractionEvent(pageCount: Int): OcrExtractionEvent =
        OcrExtractionEvent(
            stage = OcrExtractionStage.SOURCE_TRIAGE_DONE,
            pageCount = pageCount,
            selectedSource = selectedSource.name,
            fallbackReason = fallbackReason?.name,
            nativeTextAttempted = nativeTextAttempted,
            nativeTextPages = nativeTextPageCount,
            ocrPages = bitmapOcrPageCount,
            encodingSuspectPages = encodingSuspectPageCount
        )

    private data class NativePageRead(
        val report: OcrSourceTriageReport,
        val pages: List<OcrNativePageText>
    )

    private companion object {
        private const val NATIVE_PDF_TEXT_API = 35
    }
}
