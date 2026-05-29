package com.rafaelpaula.beamdocs.core.ocr

interface OcrTextExtractor {
    suspend fun extract(
        pdfPath: String,
        observer: OcrExtractionObserver = OcrExtractionObserver.None
    ): OcrExtractionResult?
}

data class OcrExtractionResult(
    val text: String,
    val pageCount: Int,
    val successfulPages: Int,
    val failedPages: Int,
    val blocks: List<OcrExtractedTextBlock> = emptyList(),
    val source: OcrExtractionSource = OcrExtractionSource.OCR
) {
    val hasText: Boolean = text.isNotBlank()
}

enum class OcrExtractionSource {
    OCR,
    NATIVE_PDF_TEXT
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
    val failedPages: Int? = null
)

enum class OcrExtractionStage {
    PDF_OPEN_STARTED,
    PDF_OPEN_FAILED,
    PDF_REJECTED_FILE_SIZE,
    PDF_REJECTED_PAGE_COUNT,
    PAGE_RENDER_STARTED,
    PAGE_RENDER_DONE,
    PAGE_PREPROCESS_STARTED,
    PAGE_PREPROCESS_DONE,
    PAGE_RECOGNITION_STARTED,
    PAGE_RECOGNITION_DONE,
    PAGE_FAILED,
    EXTRACTION_DONE
}
