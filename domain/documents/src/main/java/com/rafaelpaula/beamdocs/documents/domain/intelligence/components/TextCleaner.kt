package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrDocumentSource
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextSource
import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject

/**
 * Normalizes OCR text for different intelligence tasks.
 */
class TextCleaner @Inject constructor() {

    data class CleanedText(
        val extractionReady: String, // Preserves casing and layout hints (collapsed)
        val matchingReady: String,   // Normalized for keyword matching (ASCII-only, lowercase)
        val lines: List<String>,      // Normalized lines for position-based weighting (lowercase)
        val rawLines: List<String>    // Raw lines for entity extraction (cased)
    )

    fun clean(ocrText: String): CleanedText {
        val documentText = cleanToDocumentText(ocrText)
        return documentText.toCleanedText()
    }

    fun cleanToDocumentText(ocrText: String): OcrDocumentText {
        val rawLines = ocrText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val lines = rawLines.mapIndexed { index, rawLine ->
            OcrTextLine(
                raw = rawLine,
                normalized = normalizeAscii(rawLine).lowercase(Locale.US),
                lineIndex = index
            )
        }

        val extractionReady = ocrText.replace(Regex("[\\s\\n\\r]+"), " ").trim()

        val matchingReady = extractionReady
            .let { normalizeAscii(it) }
            .lowercase(Locale.US)

        return OcrDocumentText(
            rawText = ocrText,
            extractionReady = extractionReady,
            matchingReady = matchingReady,
            lines = lines
        )
    }

    fun cleanToDocumentText(extraction: OcrExtractionResult): OcrDocumentText {
        val structuredLines = extraction.blocks
            .flatMap { it.lines }
            .filter { it.text.isNotBlank() }

        if (structuredLines.isEmpty()) {
            return cleanToDocumentText(extraction.text)
                .copy(source = extraction.source.toDocumentTextSource())
        }

        val pageSizes = extraction.pageGeometry.associateBy { it.pageIndex }
        val lines = structuredLines.mapIndexed { index, sourceLine ->
            OcrTextLine(
                raw = sourceLine.text.trim(),
                normalized = normalizeAscii(sourceLine.text.trim()).lowercase(Locale.US),
                pageIndex = sourceLine.pageIndex,
                blockIndex = sourceLine.blockIndex,
                lineIndex = index,
                bounds = sourceLine.bounds?.let { box ->
                    pageSizes[sourceLine.pageIndex]?.let { page ->
                        OcrRelativeBounds.fromPage(box.left, box.top, box.right, box.bottom, page.width, page.height)
                    }
                }
            )
        }

        val extractionReady = extraction.text.replace(Regex("[\\s\\n\\r]+"), " ").trim()
        val matchingReady = extractionReady
            .let { normalizeAscii(it) }
            .lowercase(Locale.US)

        return OcrDocumentText(
            rawText = extraction.text,
            extractionReady = extractionReady,
            matchingReady = matchingReady,
            lines = lines,
            source = extraction.source.toDocumentTextSource()
        )
    }

    fun OcrDocumentText.toCleanedText(): CleanedText =
        CleanedText(
            extractionReady = extractionReady,
            matchingReady = matchingReady,
            lines = normalizedLines,
            rawLines = rawLines
        )

    private fun normalizeAscii(value: String): String =
        Normalizer.normalize(value.replace("ł", "l").replace("Ł", "l"), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    private fun OcrDocumentSource.toDocumentTextSource() = when (this) {
        OcrDocumentSource.OCR -> OcrTextSource.OCR
        OcrDocumentSource.NATIVE_PDF_TEXT -> OcrTextSource.NATIVE_PDF_TEXT
        OcrDocumentSource.MIXED -> OcrTextSource.MIXED
    }
}
