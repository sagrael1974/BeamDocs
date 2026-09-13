package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Stable text input for Smart Recognition.
 *
 * This starts as a lossless wrapper around the current cleaned OCR text. Future
 * slices can attach ML Kit page/block/line geometry without changing the
 * understanding pipeline contract again.
 */
data class OcrDocumentText(
    val rawText: String,
    val extractionReady: String,
    val matchingReady: String,
    val lines: List<OcrTextLine>,
    val source: OcrTextSource = OcrTextSource.OCR,
    val quality: OcrTextQuality = OcrTextQuality.UNKNOWN,
    val structuralSegments: List<OcrTextStructuralSegment> = emptyList()
) {
    val rawLines: List<String> = lines.map { it.raw }
    val normalizedLines: List<String> = lines.map { it.normalized }
}

data class OcrTextLine(
    val raw: String,
    val normalized: String,
    val pageIndex: Int? = null,
    val blockIndex: Int? = null,
    val lineIndex: Int
)

enum class OcrTextSource {
    OCR,
    NATIVE_PDF_TEXT,

    /** Native PDF text on some pages, bitmap OCR on others. */
    MIXED,
    MANUAL_FIXTURE
}

enum class OcrTextQuality {
    UNKNOWN,
    REAL_OCR,
    DEGRADED_OCR,
    SYNTHETIC_OCR,
    NATIVE_PDF_TEXT
}

data class OcrTextStructuralSegment(
    val type: OcrTextStructuralSegmentType,
    val pageIndex: Int,
    val startBlockIndex: Int,
    val endBlockIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val confidence: Int,
    val reason: String
)

enum class OcrTextStructuralSegmentType {
    HEADER,
    ADDRESS,
    PAYMENT,
    BODY,
    FOOTER,
    TABLE_LIKE
}
