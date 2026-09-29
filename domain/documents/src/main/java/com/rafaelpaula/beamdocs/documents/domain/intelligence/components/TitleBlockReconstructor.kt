package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleComplements
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleVocabulary
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingTextKeys
import com.rafaelpaula.beamdocs.documents.domain.naming.PersonNameShape
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Rebuilds a printed title block from OCR lines (pre-save slice S4.1). One place serves the
 * pre-save header and the full OCR path, because both hand their lines to
 * [DocumentTitleCandidateExtractor].
 *
 * A title set in capitals over two or three lines (`DECYZJA` / `W SPRAWIE WYMIARU PODATKU`)
 * arrives from the engine as separate lines, often separate blocks. Geometry only nominates the
 * lines; the words confirm them (S4.2, Rafael: policy A). The block starts with a line that carries
 * a title-family word, and every continuation opens with a closed subject phrase (`W SPRAWIE`,
 * `ON THE`, `ÜBER`, `RELATIVE À`, `SOBRE`, `IN MATERIA DI`, `OVER`, ...) and has no person-name
 * shape of any strength, so a name set in capitals above or below a title never joins it. A line
 * made only of the family's closed objects ([DocumentTitleComplements], S4.2b) may also join,
 * under the family line (`REZERWACJA` / `PARKINGU`) or above it (`PARKING` / `RESERVATION`),
 * with the same layout and the same person-name refusal. On the
 * page both lines carry geometry and are set in capitals, they have a similar height, the lower
 * one follows closely, they overlap horizontally (so a line of the neighbouring column never
 * joins) and they share a centre or a left edge. A line with a digit or a colon is a field, never
 * a continuation. Without geometry nothing is joined here; the extractor's text rule stays the
 * only one, since the platform reports no line positions for a PDF's own text layer.
 *
 * Letter-spaced words (`D E C Y Z J A`) are closed up in the candidate text only; the OCR text
 * itself is not changed. The engine often closes such a word only in part (`DECIS ION`,
 * `PROV VEDIMENTO`, `DECIS Ã O`); in a capital line those pieces close up too, but only when the
 * word they make is a title-family word and no piece is one on its own (slice D, policy A: the
 * word confirms the join).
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
        val second = lines.getOrNull(start + 1)
        if (!isTitleHead(lines[start]) && second != null && isTitleHead(second) &&
            completesByLayout(title = second, upper = lines[start], lower = second, line = lines[start])
        ) {
            block += second
        }
        val title = block.firstOrNull(::isTitleHead)
        while (title != null && block.size < MAX_BLOCK_LINES) {
            val next = lines.getOrNull(start + block.size) ?: break
            val joins = joinsByLayout(block.last(), next) ||
                completesByLayout(title = title, upper = block.last(), lower = next, line = next)
            if (!joins) break
            block += next
        }
        if (block.size == 1) {
            lines.getOrNull(start + 1)?.takeIf { textJoin(block.single(), it) }?.let { block += it }
        }
        return block
    }

    /** The candidate text of [parts], with letter-spaced words closed up. */
    fun display(parts: List<OcrTextLine>): String =
        NamingTextKeys.display(parts.joinToString(" ") { closeUp(it.raw) })

    /** [value] with letter-spaced words and split title-family words closed up. */
    fun closeUp(value: String): String = closeSplitFamilyWord(closeLetterSpacing(value))

    fun closeLetterSpacing(value: String): String =
        LETTER_SPACED_WORD.replace(value) { match -> match.value.replace(" ", "") }

    /**
     * Closes up, in a capital line, a run of two to [MAX_SPLIT_PIECES] letter-only pieces that
     * together make a title-family word none of them is alone (`DECIS ION` -> `DECISION`). A
     * piece with a digit (`PROV VEDIMENT0`) never joins, and neither do two words that are each
     * already a family word or a plain word pair that makes none.
     */
    fun closeSplitFamilyWord(value: String): String {
        if (!isCapitalLine(value)) return value
        val pieces = value.split(' ')
        val closed = mutableListOf<String>()
        var index = 0
        while (index < pieces.size) {
            val run = (2..MAX_SPLIT_PIECES).firstNotNullOfOrNull { size ->
                pieces.subList(index, min(index + size, pieces.size)).takeIf { it.size == size && makesFamilyWord(it) }
            }
            closed += run?.joinToString("") ?: pieces[index]
            index += run?.size ?: 1
        }
        return closed.joinToString(" ")
    }

    private fun makesFamilyWord(pieces: List<String>): Boolean =
        pieces.all { piece -> piece.isNotEmpty() && piece.all(Char::isLetter) } &&
            pieces.none(DocumentTitleVocabulary::hasFamilyWord) &&
            DocumentTitleVocabulary.hasFamilyWord(pieces.joinToString(""))

    /**
     * Whether [lower] continues the capital title line [upper]: it is its subject line
     * ([isSubjectLine]) and has no person-name shape.
     */
    fun joinsByLayout(upper: OcrTextLine, lower: OcrTextLine): Boolean =
        isSubjectLine(upper, lower) && PersonNameShape.strength(lower.raw) == PersonNameShape.Strength.NONE

    /**
     * Whether [line], one of the stacked [upper] and [lower], is a closed complement of the family
     * word of [title] ([DocumentTitleComplements]) with no person-name shape of any strength.
     */
    private fun completesByLayout(
        title: OcrTextLine,
        upper: OcrTextLine,
        lower: OcrTextLine,
        line: OcrTextLine
    ): Boolean = line.raw.none { it.isDigit() || it == ':' } &&
        stacksAbove(upper, lower) &&
        DocumentTitleComplements.completes(closeUp(title.raw), line.raw) &&
        PersonNameShape.strength(line.raw) == PersonNameShape.Strength.NONE

    private fun isTitleHead(line: OcrTextLine): Boolean =
        DocumentTitleVocabulary.hasFamilyWord(closeUp(line.raw))

    /**
     * Whether [lower] is the subject line printed under the capital title line [upper]: it opens
     * with a subject phrase and sits under [upper] on the page. Unlike [joinsByLayout] it ignores
     * the person-name shape, so a caller may read it only to choose closed text, never to show it
     * (S4.3: the qualifier of a short title form).
     */
    fun isSubjectLine(upper: OcrTextLine, lower: OcrTextLine): Boolean =
        opensWithSubject(lower.raw) && stacksAbove(upper, lower)

    /**
     * Whether the capital lines [upper] and [lower] are set as one block on the page: next in
     * reading order, similar height, a close gap, horizontal overlap (never across columns) and a
     * shared centre or left edge. A lower line with a digit or a colon is a field and never joins.
     */
    private fun stacksAbove(upper: OcrTextLine, lower: OcrTextLine): Boolean {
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

    private fun opensWithSubject(value: String): Boolean {
        val key = NamingTextKeys.dictionaryKey(value)
        return SUBJECT_OPENINGS.any { key.startsWith("$it ") }
    }

    private fun isCapitalLine(value: String): Boolean {
        val letters = value.filter(Char::isLetter)
        return letters.length >= MIN_LETTERS && letters.count(Char::isUpperCase) >= letters.length * CAPITAL_SHARE
    }

    /** Four or more single letters separated by single spaces, standing as their own word. */
    private val LETTER_SPACED_WORD = Regex("(?<![\\p{L}\\p{N}])\\p{L}(?: \\p{L}){3,}(?![\\p{L}\\p{N}])")

    /**
     * Phrases that open the subject line of a title (`DECYZJA` / `W SPRAWIE ...`), in dictionary-key
     * form, eight languages. A bare name particle (`de`, `van`, `di`) is never one: names open with
     * them too.
     */
    private val SUBJECT_OPENINGS = listOf(
        "w sprawie", "w przedmiocie", "o", "dotyczaca", "dotyczace", "dotyczacy",
        "on the", "on", "of the", "for the", "regarding", "concerning",
        "uber", "zur", "zum", "fur", "betreffend", "wegen",
        "relative a", "relatif a", "relatives a", "concernant", "portant sur",
        "sobre", "relativa a", "relativo a", "relativa al", "relativo al", "en materia de",
        "in materia di", "concernente", "riguardante",
        "relativa ao", "relativo ao", "referente a", "referente ao",
        "over", "inzake", "betreffende", "met betrekking tot"
    )

    const val MAX_BLOCK_LINES = 3

    /** A split title word arrives in at most this many pieces (`DECIS Ã O`, A065 smoke). */
    private const val MAX_SPLIT_PIECES = 3
    private const val MIN_LETTERS = 2
    private const val CAPITAL_SHARE = 0.8f

    /**
     * Line heights of one title differ at most this much (a rotated scan inflates long lines).
     * Measured on all 480 smoke cases (A065, 2026-09-29): word-confirmed title pairs 0.514-1.0; an
     * accent over a capital (`RESOLUCIÓN`) or a split word raises the title line's box.
     */
    const val MIN_HEIGHT_RATIO = 0.5f

    /**
     * The lower line starts at most this many heights of the smaller box below the upper one.
     * Measured on all 480 smoke cases (A065, 2026-09-29): word-confirmed title pairs up to 1.357,
     * pre-save included (its crop is read at a lower resolution). Geometry does not separate a
     * slogan from a product name (pre-save of the rotated brand scan: from 1.19); the words do.
     */
    const val MAX_GAP = 1.4f
    private const val MAX_OVERLAP = 0.25f

    /** Shared centre or left edge, as a fraction of the page width. */
    private const val ALIGN_TOLERANCE = 0.03f
}
