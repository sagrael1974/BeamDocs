package com.rafaelpaula.beamdocs.core.ocr

interface OcrTextExtractor {
    suspend fun extract(
        pdfPath: String,
        observer: OcrExtractionObserver = OcrExtractionObserver.None
    ): OcrExtractionResult?
}

data class OcrExtractionResult(
    /** Text of the pages that produced any, in original page order. */
    val text: String,
    /** One outcome for every page of the source PDF, including pages that produced no text. */
    val coverage: OcrExtractionCoverage,
    val blocks: List<OcrExtractedTextBlock> = emptyList(),
    val qualitySummary: OcrQualitySummary = defaultQualitySummary(
        coverage = coverage,
        text = text,
        blocks = blocks
    ),
    /**
     * Coordinate space of the pages that reported one, for the pages that did. A page
     * without an entry has no usable geometry and its blocks keep source order.
     */
    val pageGeometry: List<OcrExtractedPageGeometry> = emptyList()
) {
    val hasText: Boolean = text.isNotBlank()

    val source: OcrDocumentSource = coverage.documentSource
}

private fun defaultQualitySummary(
    coverage: OcrExtractionCoverage,
    text: String,
    blocks: List<OcrExtractedTextBlock>
): OcrQualitySummary {
    val sourceByPage = coverage.pages
        .filter { it.outcome != OcrPageOutcome.OCR_FAILED }
        .mapNotNull { page -> page.outcome.pageSource?.let { page.pageIndex to it } }
    val pages = if (blocks.isEmpty()) {
        val firstPageIndex = sourceByPage.firstOrNull()?.first
        sourceByPage.map { (pageIndex, source) ->
            val pageText = if (pageIndex == firstPageIndex) text else ""
            OcrQualityScorer.scorePage(
                pageIndex = pageIndex,
                source = source,
                text = pageText,
                blockCount = 0,
                lineCount = pageText.lines().count { it.isNotBlank() },
                usedPreprocessFallback = false
            )
        }
    } else {
        val sources = sourceByPage.toMap()
        blocks.groupBy { it.pageIndex }.map { (pageIndex, pageBlocks) ->
            val pageText = pageBlocks.joinToString(separator = "\n\n") { block ->
                block.lines.joinToString(separator = "\n") { it.text }
            }
            OcrQualityScorer.scorePage(
                pageIndex = pageIndex,
                source = sources[pageIndex] ?: OcrExtractionSource.OCR,
                text = pageText,
                blockCount = pageBlocks.size,
                lineCount = pageBlocks.sumOf { it.lines.size },
                usedPreprocessFallback = false
            )
        }
    }
    return OcrQualityScorer.summarize(pages)
}

/** The source of one page's text. A document mixing both is [OcrDocumentSource.MIXED]. */
enum class OcrExtractionSource {
    OCR,
    NATIVE_PDF_TEXT
}

/**
 * Where one page's text sits. [width] and [height] describe the same space as every bounding
 * box and corner of that page, so a consumer can reason about columns without knowing which
 * engine produced them.
 */
data class OcrExtractedPageGeometry(
    val pageIndex: Int,
    val width: Int,
    val height: Int,
    val coordUnit: String
)

/**
 * One recognized block. Geometry is optional throughout: an engine that reports none, or
 * reports it for the block but not for the lines inside it, leaves those fields empty rather
 * than borrowing a bound from a neighbour.
 */
data class OcrExtractedTextBlock(
    val pageIndex: Int,
    val blockIndex: Int,
    val lines: List<OcrExtractedTextLine>,
    val bounds: CanonicalOcrBox? = null,
    val corners: List<CanonicalOcrPoint> = emptyList(),
    val angleDeg: Float? = null
)

data class OcrExtractedTextLine(
    val text: String,
    val pageIndex: Int,
    val blockIndex: Int,
    val lineIndex: Int,
    val bounds: CanonicalOcrBox? = null,
    val corners: List<CanonicalOcrPoint> = emptyList(),
    val angleDeg: Float? = null
)

interface OcrExtractionObserver {
    fun record(event: OcrExtractionEvent)

    object None : OcrExtractionObserver {
        override fun record(event: OcrExtractionEvent) = Unit
    }
}

data class OcrExtractionEvent(
    val stage: OcrExtractionStage,
    val pageIndex: Int? = null,
    val pageCount: Int? = null,
    val width: Int? = null,
    val height: Int? = null,
    val successfulPages: Int? = null,
    val failedPages: Int? = null,
    val skippedPages: Int? = null,
    val selectedSource: String? = null,
    val fallbackReason: String? = null,
    val nativeTextAttempted: Boolean? = null,
    val nativeTextPages: Int? = null,
    val ocrPages: Int? = null,
    val encodingSuspectPages: Int? = null
)

enum class OcrExtractionStage {
    PDF_OPEN_STARTED,
    PDF_OPEN_FAILED,
    PDF_REJECTED_FILE_SIZE,
    PDF_REJECTED_PAGE_COUNT,
    SOURCE_TRIAGE_DONE,
    PAGE_RENDER_STARTED,
    PAGE_RENDER_DONE,
    PAGE_PREPROCESS_STARTED,
    PAGE_PREPROCESS_DONE,
    PAGE_RECOGNITION_STARTED,
    PAGE_RECOGNITION_DONE,
    PAGE_FAILED,
    EXTRACTION_DONE
}
