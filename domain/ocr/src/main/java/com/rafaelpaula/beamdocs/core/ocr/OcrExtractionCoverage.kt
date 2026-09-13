package com.rafaelpaula.beamdocs.core.ocr

/**
 * What text extraction did with every page of a PDF: one entry per page, in page order, so page
 * identities survive skipped and failed pages. Total pages, pages that went through bitmap OCR
 * and pages whose text is missing are separate figures, never folded into one page count.
 */
data class OcrExtractionCoverage(
    val totalPages: Int,
    val pages: List<OcrPageCoverage>
) {
    val nativeTextPageCount: Int = pages.count { it.outcome == OcrPageOutcome.NATIVE_TEXT }
    val bitmapOcrAttemptedPageCount: Int = pages.count { it.outcome.isBitmapOcrAttempt }
    val failedPageIndices: List<Int> = pageIndicesWith(OcrPageOutcome.OCR_FAILED)
    val skippedPageIndices: List<Int> = pageIndicesWith(OcrPageOutcome.SKIPPED_BY_BUDGET)

    /** No page failed and none was skipped. A page recognized as empty still counts as covered. */
    val isComplete: Boolean = failedPageIndices.isEmpty() && skippedPageIndices.isEmpty()

    val documentSource: OcrDocumentSource = when {
        nativeTextPageCount > 0 && bitmapOcrAttemptedPageCount > 0 -> OcrDocumentSource.MIXED
        nativeTextPageCount > 0 -> OcrDocumentSource.NATIVE_PDF_TEXT
        else -> OcrDocumentSource.OCR
    }

    private fun pageIndicesWith(outcome: OcrPageOutcome): List<Int> =
        pages.filter { it.outcome == outcome }.map { it.pageIndex }

    companion object {
        fun uniform(totalPages: Int, outcome: OcrPageOutcome): OcrExtractionCoverage =
            OcrExtractionCoverage(
                totalPages = totalPages,
                pages = (0 until totalPages).map { OcrPageCoverage(pageIndex = it, outcome = outcome) }
            )
    }
}

data class OcrPageCoverage(
    val pageIndex: Int,
    val outcome: OcrPageOutcome
)

/**
 * The fate of one page. Names are persisted in canonical OCR layout JSON; rename none of them.
 */
enum class OcrPageOutcome(val pageSource: OcrExtractionSource?) {
    /** The page's own text layer passed triage and is the page's text. */
    NATIVE_TEXT(OcrExtractionSource.NATIVE_PDF_TEXT),

    /** Bitmap OCR recognized text on the page. */
    OCR_TEXT(OcrExtractionSource.OCR),

    /** Bitmap OCR finished without error and recognized nothing; not proof the page is blank. */
    OCR_NO_TEXT(OcrExtractionSource.OCR),

    /**
     * Bitmap OCR was attempted and failed, or recognized nothing usable in place of native text rejected
     * as suspect encoding; the page contributes no text.
     */
    OCR_FAILED(OcrExtractionSource.OCR),

    /** The page needed bitmap OCR after the page budget was spent and was not processed. */
    SKIPPED_BY_BUDGET(null);

    val isBitmapOcrAttempt: Boolean
        get() = pageSource == OcrExtractionSource.OCR
}

/** Where a document's text came from as a whole. Names are persisted as the artifact source kind. */
enum class OcrDocumentSource {
    NATIVE_PDF_TEXT,
    OCR,
    MIXED
}
