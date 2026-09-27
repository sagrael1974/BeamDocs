package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingTextKeys
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Rebuilds a printed title block from OCR lines (pre-save slice S4.1). One place serves the
 * pre-save header and the full OCR path, because both hand their lines to
 * [DocumentTitleCandidateExtractor].
 *
 * A title set in capitals over two or three lines (`DECYZJA` / `W SPRAWIE WYMIARU PODATKU`,
 * `REZERWACJA` / `PARKINGU`) arrives from the engine as separate lines, often separate blocks. The
 * lines form one block only when the page says so: both carry geometry, both are set in capitals,
 * they have a similar height, the lower one follows closely, they overlap horizontally (so a line
 * of the neighbouring column never joins) and they share a centre or a left edge. A line with a
 * digit or a colon is a field, never a continuation. Without geometry nothing is joined here; the
 * extractor's text rule stays the only one, since the platform reports no line positions for a
 * PDF's own text layer.
 *
 * Letter-spaced words (`D E C Y Z J A`) are closed up in the candidate text only; the OCR text
 * itself is not changed.
 */
internal object TitleBlockReconstructor {

    /**
     * The lines of the title block that starts at [start]: layout joins first, up to
     * [MAX_BLOCK_LINES]; otherwise one [textJoin] continuation, as before S4.1.
     */
    fun block(
        lines: List<OcrTextLine>,
        start: Int,
        textJoin: (OcrTextLine, OcrTextLine) -> Boolean
    ): List<OcrTextLine> {
        val block = mutableListOf(lines[start])
        while (block.size < MAX_BLOCK_LINES) {
            val next = lines.getOrNull(start + block.size) ?: break
            if (!joinsByLayout(block.last(), next)) break
            block += next
        }
        if (block.size == 1) {
            lines.getOrNull(start + 1)?.takeIf { textJoin(block.single(), it) }?.let { block += it }
        }
        return block
    }

    /** The candidate text of [parts], with letter-spaced words closed up. */
    fun display(parts: List<OcrTextLine>): String =
        NamingTextKeys.display(parts.joinToString(" ") { closeLetterSpacing(it.raw) })

    fun closeLetterSpacing(value: String): String =
        LETTER_SPACED_WORD.replace(value) { match -> match.value.replace(" ", "") }

    /** Whether [lower] continues the capital title line [upper] on the page. */
    fun joinsByLayout(upper: OcrTextLine, lower: OcrTextLine): Boolean {
        val a = upper.bounds ?: return false
        val b = lower.bounds ?: return false
        if (upper.pageIndex != lower.pageIndex || lower.lineIndex != upper.lineIndex + 1) return false
        if (lower.raw.any { it.isDigit() || it == ':' }) return false
        if (!isCapitalLine(upper.raw) || !isCapitalLine(lower.raw)) return false
        val upperHeight = a.bottom - a.top
        val lowerHeight = b.bottom - b.top
        val minHeight = min(upperHeight, lowerHeight)
        if (minHeight <= 0f || minHeight / max(upperHeight, lowerHeight) < MIN_HEIGHT_RATIO) return false
        val gap = b.top - a.bottom
        if (gap < -MAX_OVERLAP * minHeight || gap > MAX_GAP * minHeight) return false
        if (min(a.right, b.right) <= max(a.left, b.left)) return false
        val centred = abs((a.left + a.right) - (b.left + b.right)) / 2f <= ALIGN_TOLERANCE
        val leftAligned = abs(a.left - b.left) <= ALIGN_TOLERANCE
        return centred || leftAligned
    }

    private fun isCapitalLine(value: String): Boolean {
        val letters = value.filter(Char::isLetter)
        return letters.length >= MIN_LETTERS && letters.count(Char::isUpperCase) >= letters.length * CAPITAL_SHARE
    }

    /** Four or more single letters separated by single spaces, standing as their own word. */
    private val LETTER_SPACED_WORD = Regex("(?<![\\p{L}\\p{N}])\\p{L}(?: \\p{L}){3,}(?![\\p{L}\\p{N}])")

    const val MAX_BLOCK_LINES = 3
    private const val MIN_LETTERS = 2
    private const val CAPITAL_SHARE = 0.8f

    /** Line heights of one title differ at most this much (a rotated scan inflates long lines). */
    private const val MIN_HEIGHT_RATIO = 0.6f

    /**
     * The lower line starts at most this many heights of the lower box below the upper one.
     * Measured on the S4.0 smoke (A065): title blocks 0.2-1.18 (a capital line without descenders
     * has a low box), a large slogan over a product name 1.33 on the rotated scan and 2.3 on the
     * clean one.
     */
    private const val MAX_GAP = 1.25f
    private const val MAX_OVERLAP = 0.25f

    /** Shared centre or left edge, as a fraction of the page width. */
    private const val ALIGN_TOLERANCE = 0.03f
}
