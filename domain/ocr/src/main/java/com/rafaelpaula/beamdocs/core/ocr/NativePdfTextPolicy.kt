package com.rafaelpaula.beamdocs.core.ocr

object NativePdfTextPolicy {
    fun isUsable(pageTexts: List<String>): Boolean =
        OcrSourceTriagePolicy.evaluateNativeText(pageTexts).selectedSource == OcrExtractionSource.NATIVE_PDF_TEXT
}
