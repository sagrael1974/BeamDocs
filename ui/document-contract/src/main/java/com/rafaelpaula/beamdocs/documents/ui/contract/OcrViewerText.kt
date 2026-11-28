package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayout
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.ocr.formatting.CanonicalOcrTextLayoutMapper

/**
 * The one text the recognized-text viewer renders, selects, copies and shares, with entity spans
 * indexing that same text (design plan §3, Slice 16). Nothing is filtered or rewritten: the stored
 * canonical layout decides blocks and page order when it is readable and has text, otherwise the
 * stored flat text is formatted into blocks. Both copy and share hand over [plainText]; every
 * readable block's lines joined by a newline are exactly its range of [plainText].
 *
 * [coverage] is the decoded page coverage, not a finished notice: the panel labels it with the
 * displayed page order in composition ([chooseOcrCoverageNotice]), so preparing the text never
 * depends on the layout.
 */
data class OcrViewerText(
    val plainText: String,
    val readableBlocks: List<OcrTextBlock>,
    val entitySpans: List<OcrTextEntitySpan>,
    val wordCount: Int,
    val coverage: OcrExtractionCoverage?
) {
    companion object {
        /** Nothing recognized: what the viewer shows before any text exists to prepare. */
        val EMPTY = OcrViewerText(
            plainText = "",
            readableBlocks = emptyList(),
            entitySpans = emptyList(),
            wordCount = 0,
            coverage = null
        )

        fun prepare(
            text: String?,
            layoutJson: String?,
            entityReader: OcrTextEntityReader = OcrTextEntityReader.default()
        ): OcrViewerText {
            val canonical = layoutJson?.let { json ->
                runCatching { CanonicalOcrLayoutCodec.decode(json) }.getOrNull()
            }
            val layout: OcrTextLayout = canonical
                ?.let(CanonicalOcrTextLayoutMapper::toLayout)
                ?.takeIf { it.blocks.isNotEmpty() && it.plainText.isNotBlank() }
                ?: entityReader.read(text.orEmpty()).layout
            val plainText = layout.plainText
            return OcrViewerText(
                plainText = plainText,
                readableBlocks = layout.blocks.filter { block -> block.lines.any { it.text.isNotBlank() } },
                entitySpans = entityReader.read(layout).entities,
                wordCount = plainText.trim().takeIf { it.isNotBlank() }?.split(Regex("\\s+"))?.size ?: 0,
                coverage = canonical?.coverage
            )
        }
    }
}
