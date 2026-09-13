package com.rafaelpaula.beamdocs.core.ocr

object OcrSourceTriagePolicy {

    fun nativeUnavailable(pageCount: Int): OcrSourceTriageReport =
        allPagesNeedBitmapOcr(
            pageCount = pageCount,
            nativeTextAttempted = false,
            fallbackReason = OcrSourceFallbackReason.NATIVE_TEXT_UNAVAILABLE
        )

    fun nativeExtractionFailed(pageCount: Int): OcrSourceTriageReport =
        allPagesNeedBitmapOcr(
            pageCount = pageCount,
            nativeTextAttempted = true,
            fallbackReason = OcrSourceFallbackReason.NATIVE_TEXT_EXTRACTION_FAILED
        )

    /**
     * Decides every page on its own text. A rejected page sends only itself to bitmap OCR, and an
     * accepted page keeps its native text whatever its neighbours hold. No whole-document minimum
     * overrides a page decision: a short document can be correct, and whether its text is useful
     * enough for Smart Organization is for the Smart owners to judge, not for source triage.
     */
    fun evaluateNativeText(pageTexts: List<String>): OcrSourceTriageReport {
        if (pageTexts.isEmpty()) {
            return allPagesNeedBitmapOcr(
                pageCount = 0,
                nativeTextAttempted = true,
                fallbackReason = OcrSourceFallbackReason.NATIVE_TEXT_EMPTY_DOCUMENT
            )
        }

        val pageDecisions = pageTexts.mapIndexed { pageIndex, text ->
            val pageReason = pageFallbackReason(text)
            OcrPageSourceDecision(
                pageIndex = pageIndex,
                selectedSource = if (pageReason == null) {
                    OcrExtractionSource.NATIVE_PDF_TEXT
                } else {
                    OcrExtractionSource.OCR
                },
                reason = pageReason ?: OcrSourceFallbackReason.NATIVE_TEXT_ACCEPTED
            )
        }

        return OcrSourceTriageReport(
            nativeTextAttempted = true,
            fallbackReason = pageDecisions.firstOrNull { it.selectedSource == OcrExtractionSource.OCR }?.reason,
            pageDecisions = pageDecisions
        )
    }

    private fun allPagesNeedBitmapOcr(
        pageCount: Int,
        nativeTextAttempted: Boolean,
        fallbackReason: OcrSourceFallbackReason
    ): OcrSourceTriageReport =
        OcrSourceTriageReport(
            nativeTextAttempted = nativeTextAttempted,
            fallbackReason = fallbackReason,
            pageDecisions = (0 until pageCount).map { pageIndex ->
                OcrPageSourceDecision(
                    pageIndex = pageIndex,
                    selectedSource = OcrExtractionSource.OCR,
                    reason = fallbackReason
                )
            }
        )

    private fun pageFallbackReason(text: String): OcrSourceFallbackReason? = when {
        text.count(Char::isLetterOrDigit) < MIN_PAGE_TEXT_CHARS ->
            OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT
        wordCount(text) < MIN_PAGE_WORDS ->
            OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT
        else -> null
    }

    private fun wordCount(text: String): Int =
        text.split(Regex("\\s+")).count { token -> token.any(Char::isLetterOrDigit) }

    private const val MIN_PAGE_TEXT_CHARS = 24
    private const val MIN_PAGE_WORDS = 3
}

data class OcrSourceTriageReport(
    val nativeTextAttempted: Boolean,
    /** Why the first page that needs bitmap OCR was rejected; null when every page keeps native text. */
    val fallbackReason: OcrSourceFallbackReason?,
    val pageDecisions: List<OcrPageSourceDecision>
) {
    val nativeTextPageCount: Int = pageDecisions.count { it.selectedSource == OcrExtractionSource.NATIVE_PDF_TEXT }
    val bitmapOcrPageCount: Int = pageDecisions.count { it.selectedSource == OcrExtractionSource.OCR }

    /** The triage outcome before the bitmap OCR page budget is applied. */
    val selectedSource: OcrDocumentSource = when {
        nativeTextPageCount > 0 && bitmapOcrPageCount > 0 -> OcrDocumentSource.MIXED
        nativeTextPageCount > 0 -> OcrDocumentSource.NATIVE_PDF_TEXT
        else -> OcrDocumentSource.OCR
    }
}

data class OcrPageSourceDecision(
    val pageIndex: Int,
    val selectedSource: OcrExtractionSource,
    val reason: OcrSourceFallbackReason
)

enum class OcrSourceFallbackReason {
    NATIVE_TEXT_ACCEPTED,
    NATIVE_TEXT_UNAVAILABLE,
    NATIVE_TEXT_EXTRACTION_FAILED,
    NATIVE_TEXT_EMPTY_DOCUMENT,
    NATIVE_TEXT_PAGE_TOO_SHORT
}
