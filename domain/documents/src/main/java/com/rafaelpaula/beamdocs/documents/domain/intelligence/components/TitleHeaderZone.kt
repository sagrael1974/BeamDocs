package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine

/**
 * Where a title candidate stands in the header zone of the first page (OCR close-out plan, Z4/R3d):
 * the number of lines above it that are not letterhead data. Address, date, payment, amount, table
 * and recipient-label lines ([TitleLocalContext.kind]) do not use up
 * [TitleCandidateRefusals.HEADER_LINE_LIMIT], so a title printed under a long letterhead stays in
 * the zone, while a family word after fifteen lines of text does not.
 *
 * A line that looks like a person counts as text: plain German nouns read as names
 * ([TitleLocalContext.LineKind.PERSON]) and would otherwise let body text into the zone (Z4 tuning
 * split). Only the reading position changes; the layout score still uses the printed position.
 *
 * Kinds are read lazily, only for a candidate past the limit and only up to it: this runs on every
 * analysis and is inside the Smart p95 gate.
 */
internal class TitleHeaderZone(private val pageLines: List<OcrTextLine>) {

    private val textLinesBefore = IntArray(pageLines.size + 1)
    private var known = 0

    fun position(index: Int): Int {
        if (index < TitleCandidateRefusals.HEADER_LINE_LIMIT) return index
        while (known < index) {
            val isData = TitleLocalContext.kind(pageLines[known].raw) in LETTERHEAD_DATA
            textLinesBefore[known + 1] = textLinesBefore[known] + if (isData) 0 else 1
            known++
        }
        return textLinesBefore[index]
    }

    private companion object {
        val LETTERHEAD_DATA = setOf(
            TitleLocalContext.LineKind.ADDRESS,
            TitleLocalContext.LineKind.DATE,
            TitleLocalContext.LineKind.PAYMENT,
            TitleLocalContext.LineKind.AMOUNT,
            TitleLocalContext.LineKind.TABLE_ROW,
            TitleLocalContext.LineKind.RECIPIENT_LABEL
        )
    }
}
