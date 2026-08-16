package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

/** Preserves completed OCR analysis when a post-scan review is saved. */
object PostScanOcrEnqueuePolicy {
    fun shouldEnqueuePostScanOcr(
        ocrStatus: OcrStatus,
        hasExtractedText: Boolean
    ): Boolean = when (ocrStatus) {
        OcrStatus.NONE -> true
        OcrStatus.PENDING, OcrStatus.PROCESSING -> false
        OcrStatus.DONE -> !hasExtractedText
        OcrStatus.NO_TEXT, OcrStatus.FAILED -> true
    }
}
