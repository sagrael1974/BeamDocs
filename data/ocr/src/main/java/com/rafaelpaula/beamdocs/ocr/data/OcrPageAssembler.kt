package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedPageGeometry
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrPageCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.core.ocr.OcrPageQuality
import com.rafaelpaula.beamdocs.core.ocr.OcrPageRoute
import com.rafaelpaula.beamdocs.core.ocr.OcrPlannedPage
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityScorer
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriagePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** What a page's own PDF text layer holds, in the blocks native extraction found. */
internal data class OcrNativePageText(
    val text: String,
    val blocks: List<OcrExtractedTextBlock>,
    val geometry: OcrExtractedPageGeometry? = null
)

/** One page as bitmap OCR recognized it, after that page's internal retries. */
internal data class OcrRecognizedPage(
    val text: String,
    val blocks: List<OcrExtractedTextBlock>,
    val quality: OcrPageQuality,
    val geometry: OcrExtractedPageGeometry? = null
)

/**
 * Builds one extraction result from a page plan, in original page order. Native pages contribute
 * their own text layer and bitmap pages are recognized one at a time. A page whose recognition
 * throws is recorded as failed and every other page is kept; its rejected native text is never
 * used instead. Cancellation is not a page failure: it propagates and no result is produced.
 *
 * A page OCRed because its native text was suspect encoding keeps its candidate only when triage
 * accepts it as a replacement. An empty, too short or itself damaged candidate leaves the page
 * unread, recorded as failed, so coverage reports it instead of dropping the page silently.
 */
internal object OcrPageAssembler {

    suspend fun assemble(
        plan: List<OcrPlannedPage>,
        nativePages: List<OcrNativePageText>,
        recognize: suspend (pageIndex: Int) -> OcrRecognizedPage,
        onPageFailed: (pageIndex: Int) -> Unit,
        onReplacementRejected: (pageIndex: Int) -> Unit = {}
    ): OcrExtractionResult {
        val pageTexts = mutableListOf<String>()
        val blocks = mutableListOf<OcrExtractedTextBlock>()
        val quality = mutableListOf<OcrPageQuality>()
        // Only pages whose text is kept contribute a coordinate space, so a rejected or failed
        // page never leaves geometry behind for text that is not there.
        val pageGeometry = mutableListOf<OcrExtractedPageGeometry>()

        val coveragePages = plan.sortedBy { it.pageIndex }.map { planned ->
            currentCoroutineContext().ensureActive()
            val outcome = when (planned.route) {
                OcrPageRoute.NATIVE_TEXT -> {
                    val page = nativePages[planned.pageIndex]
                    pageTexts += page.text
                    blocks += page.blocks
                    page.geometry?.let { pageGeometry += it }
                    quality += OcrQualityScorer.scorePage(
                        pageIndex = planned.pageIndex,
                        source = OcrExtractionSource.NATIVE_PDF_TEXT,
                        text = page.text,
                        blockCount = page.blocks.size,
                        lineCount = page.blocks.sumOf { it.lines.size },
                        usedPreprocessFallback = false
                    )
                    OcrPageOutcome.NATIVE_TEXT
                }
                OcrPageRoute.BITMAP_OCR -> {
                    val page = try {
                        recognize(planned.pageIndex)
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        null
                    }
                    if (page == null) {
                        onPageFailed(planned.pageIndex)
                        OcrPageOutcome.OCR_FAILED
                    } else if (
                        planned.replacesEncodingSuspectText &&
                        !OcrSourceTriagePolicy.acceptsEncodingSuspectReplacement(page.text)
                    ) {
                        onReplacementRejected(planned.pageIndex)
                        OcrPageOutcome.OCR_FAILED
                    } else {
                        pageTexts += page.text
                        blocks += page.blocks
                        page.geometry?.let { pageGeometry += it }
                        quality += page.quality
                        if (page.text.isBlank()) OcrPageOutcome.OCR_NO_TEXT else OcrPageOutcome.OCR_TEXT
                    }
                }
                OcrPageRoute.SKIPPED_BY_BUDGET -> OcrPageOutcome.SKIPPED_BY_BUDGET
            }
            OcrPageCoverage(pageIndex = planned.pageIndex, outcome = outcome)
        }

        return OcrExtractionResult(
            text = pageTexts.filter { it.isNotBlank() }.joinToString(separator = "\n\n").trim(),
            coverage = OcrExtractionCoverage(totalPages = coveragePages.size, pages = coveragePages),
            blocks = blocks,
            qualitySummary = OcrQualityScorer.summarize(quality),
            pageGeometry = pageGeometry.toList()
        )
    }
}
