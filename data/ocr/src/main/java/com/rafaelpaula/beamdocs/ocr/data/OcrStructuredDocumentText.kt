package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutBuilder
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrStructuralSegmenter
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner

/**
 * The one way an extraction becomes analysis input: its canonical layout, and the structured text
 * with line geometry and structural segments. The full OCR analysis and the pre-save header both
 * read through it, so the title and context rules see the same kind of input on either path.
 */
internal class OcrStructuredDocumentText(
    val layout: CanonicalOcrLayout,
    val documentText: OcrDocumentText
) {
    companion object {
        private val segmenter = OcrStructuralSegmenter()

        fun of(extraction: OcrExtractionResult, textCleaner: TextCleaner): OcrStructuredDocumentText {
            val layout = CanonicalOcrLayoutBuilder.fromExtraction(extraction)
            return OcrStructuredDocumentText(
                layout = layout,
                documentText = textCleaner.cleanToDocumentText(extraction).copy(
                    structuralSegments = segmenter.analyze(layout).segments
                )
            )
        }
    }
}
