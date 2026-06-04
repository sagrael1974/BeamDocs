package com.rafaelpaula.beamdocs.core.ocr

object OcrSourceTriagePolicy {

    fun nativeUnavailable(pageCount: Int): OcrSourceTriageReport =
        ocrFallbackReport(
            pageCount = pageCount,
            nativeTextAttempted = false,
            fallbackReason = OcrSourceFallbackReason.NATIVE_TEXT_UNAVAILABLE
        )

    fun nativeExtractionFailed(pageCount: Int): OcrSourceTriageReport =
        ocrFallbackReport(
            pageCount = pageCount,
            nativeTextAttempted = true,
            fallbackReason = OcrSourceFallbackReason.NATIVE_TEXT_EXTRACTION_FAILED
        )

    fun evaluateNativeText(pageTexts: List<String>): OcrSourceTriageReport {
        if (pageTexts.isEmpty()) {
            return ocrFallbackReport(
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

        val rejectedPage = pageDecisions.firstOrNull { it.selectedSource == OcrExtractionSource.OCR }
        if (rejectedPage != null) {
            return OcrSourceTriageReport(
                nativeTextAttempted = true,
                selectedSource = OcrExtractionSource.OCR,
                fallbackReason = rejectedPage.reason,
                pageDecisions = pageTexts.indices.map { pageIndex ->
                    OcrPageSourceDecision(
                        pageIndex = pageIndex,
                        selectedSource = OcrExtractionSource.OCR,
                        reason = rejectedPage.reason
                    )
                }
            )
        }

        val documentText = pageTexts.joinToString(" ")
        val documentReason = documentFallbackReason(documentText)
        if (documentReason != null) {
            return ocrFallbackReport(
                pageCount = pageTexts.size,
                nativeTextAttempted = true,
                fallbackReason = documentReason
            )
        }

        return OcrSourceTriageReport(
            nativeTextAttempted = true,
            selectedSource = OcrExtractionSource.NATIVE_PDF_TEXT,
            fallbackReason = null,
            pageDecisions = pageDecisions
        )
    }

    private fun ocrFallbackReport(
        pageCount: Int,
        nativeTextAttempted: Boolean,
        fallbackReason: OcrSourceFallbackReason
    ): OcrSourceTriageReport =
        OcrSourceTriageReport(
            nativeTextAttempted = nativeTextAttempted,
            selectedSource = OcrExtractionSource.OCR,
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

    private fun documentFallbackReason(text: String): OcrSourceFallbackReason? = when {
        text.count(Char::isLetterOrDigit) < MIN_DOCUMENT_TEXT_CHARS ->
            OcrSourceFallbackReason.NATIVE_TEXT_DOCUMENT_TOO_SHORT
        wordCount(text) < MIN_DOCUMENT_WORDS ->
            OcrSourceFallbackReason.NATIVE_TEXT_DOCUMENT_TOO_SHORT
        else -> null
    }

    private fun wordCount(text: String): Int =
        text.split(Regex("\\s+")).count { token -> token.any(Char::isLetterOrDigit) }

    private const val MIN_DOCUMENT_TEXT_CHARS = 80
    private const val MIN_DOCUMENT_WORDS = 8
    private const val MIN_PAGE_TEXT_CHARS = 24
    private const val MIN_PAGE_WORDS = 3
}

data class OcrSourceTriageReport(
    val nativeTextAttempted: Boolean,
    val selectedSource: OcrExtractionSource,
    val fallbackReason: OcrSourceFallbackReason?,
    val pageDecisions: List<OcrPageSourceDecision>
)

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
    NATIVE_TEXT_PAGE_TOO_SHORT,
    NATIVE_TEXT_DOCUMENT_TOO_SHORT
}
