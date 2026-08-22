package com.rafaelpaula.beamdocs.core.ocr

interface OcrTextExtractor {
    suspend fun extract(
        pdfPath: String,
        observer: OcrExtractionObserver = OcrExtractionObserver.None
    ): OcrExtractionResult?
}

data class OcrExtractionResult(
    val text: String,
    /** Number of pages this result actually covers (blocks, quality and layout span these). */
    val pageCount: Int,
    val successfulPages: Int,
    val failedPages: Int,
    /**
     * Total pages in the source PDF. Equals [pageCount] unless OCR was capped to
     * the first [pageCount] pages (head-only OCR of a long document).
     */
    val documentPageCount: Int = pageCount,
    val blocks: List<OcrExtractedTextBlock> = emptyList(),
    val source: OcrExtractionSource = OcrExtractionSource.OCR,
    val sourceReport: OcrSourceTriageReport = defaultSourceReport(source = source, pageCount = pageCount),
    val qualitySummary: OcrQualitySummary = defaultQualitySummary(
        source = source,
        pageCount = pageCount,
        text = text,
        blocks = blocks
    )
) {
    val hasText: Boolean = text.isNotBlank()

    /** True when OCR covered fewer pages than the source PDF has (head-only OCR). */
    val wasTruncated: Boolean = documentPageCount > pageCount
}

private fun defaultQualitySummary(
    source: OcrExtractionSource,
    pageCount: Int,
    text: String,
    blocks: List<OcrExtractedTextBlock>
): OcrQualitySummary {
    val pages = if (blocks.isEmpty()) {
        (0 until pageCount).map { pageIndex ->
            OcrQualityScorer.scorePage(
                pageIndex = pageIndex,
                source = source,
                text = if (pageIndex == 0) text else "",
                blockCount = 0,
                lineCount = text.lines().count { it.isNotBlank() },
                usedPreprocessFallback = false
            )
        }
    } else {
        blocks.groupBy { it.pageIndex }.map { (pageIndex, pageBlocks) ->
            val pageText = pageBlocks.joinToString(separator = "\n\n") { block ->
                block.lines.joinToString(separator = "\n") { it.text }
            }
            OcrQualityScorer.scorePage(
                pageIndex = pageIndex,
                source = source,
                text = pageText,
                blockCount = pageBlocks.size,
                lineCount = pageBlocks.sumOf { it.lines.size },
                usedPreprocessFallback = false
            )
        }
    }
    return OcrQualityScorer.summarize(pages)
}

enum class OcrExtractionSource {
    OCR,
    NATIVE_PDF_TEXT
}

private fun defaultSourceReport(
    source: OcrExtractionSource,
    pageCount: Int
): OcrSourceTriageReport {
    val reason = when (source) {
        OcrExtractionSource.OCR -> OcrSourceFallbackReason.NATIVE_TEXT_UNAVAILABLE
        OcrExtractionSource.NATIVE_PDF_TEXT -> OcrSourceFallbackReason.NATIVE_TEXT_ACCEPTED
    }
    return OcrSourceTriageReport(
        nativeTextAttempted = false,
        selectedSource = source,
        fallbackReason = if (source == OcrExtractionSource.OCR) reason else null,
        pageDecisions = (0 until pageCount).map { pageIndex ->
            OcrPageSourceDecision(
                pageIndex = pageIndex,
                selectedSource = source,
                reason = reason
            )
        }
    )
}

data class OcrExtractedTextBlock(
    val pageIndex: Int,
    val blockIndex: Int,
    val lines: List<OcrExtractedTextLine>
)

data class OcrExtractedTextLine(
    val text: String,
    val pageIndex: Int,
    val blockIndex: Int,
    val lineIndex: Int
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
    val selectedSource: String? = null,
    val fallbackReason: String? = null,
    val nativeTextAttempted: Boolean? = null,
    val nativeTextPages: Int? = null,
    val ocrPages: Int? = null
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
