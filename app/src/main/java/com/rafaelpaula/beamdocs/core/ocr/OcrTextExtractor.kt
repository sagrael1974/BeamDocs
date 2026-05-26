package com.rafaelpaula.beamdocs.core.ocr

interface OcrTextExtractor {
    suspend fun extract(pdfPath: String): OcrExtractionResult?
}

data class OcrExtractionResult(
    val text: String,
    val pageCount: Int,
    val successfulPages: Int,
    val failedPages: Int
) {
    val hasText: Boolean = text.isNotBlank()
}
