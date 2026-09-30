package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleVocabulary
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingTextKeys
import com.rafaelpaula.beamdocs.documents.domain.naming.PersonNameShape

/**
 * The local context of a title candidate (OCR naming quality plan, slice 8c):
 * does the candidate belong to address, recipient or payment data, or is it an
 * independent header next to them?
 *
 * - Data in the candidate itself refuses it.
 * - Data on one side only neither refuses nor confirms: the candidate still
 *   has to pass every other title rule.
 * - Data on both sides refuses only when the two sides form one coherent
 *   address, recipient or payment context; an issuer address above and a
 *   document date below do not.
 *
 * The context never depends on OCR blocks or segments. Neighbours are visual
 * when the lines have page geometry: the nearest line above and below that
 * overlaps the candidate horizontally (so another column is not a neighbour)
 * and lies within [MAX_CENTRE_GAP] line heights (so a separated block is not
 * one). Without geometry they are the lines before and after in reading order.
 */
internal object TitleLocalContext {

    /** What a line looks like to the title rule. Signals, not recognition. */
    enum class LineKind { RECIPIENT_LABEL, PAYMENT, ADDRESS, AMOUNT, TABLE_ROW, DATE, PERSON, WEAK_PERSON, OTHER }

    /** [ownText] replaces the candidate's printed lines when the candidate is only a part of them. */
    fun refusals(
        candidate: List<OcrTextLine>,
        pageLines: List<OcrTextLine>,
        position: Int,
        ownText: String? = null
    ): Set<TitleBlockReason> =
        buildSet {
            when (kind(ownText ?: candidate.joinToString(" ") { it.raw })) {
                LineKind.PAYMENT -> add(TitleBlockReason.PAYMENT_TERMS)
                LineKind.ADDRESS -> add(TitleBlockReason.ADDRESS_LIKE)
                LineKind.AMOUNT, LineKind.TABLE_ROW -> add(TitleBlockReason.TABLE_LIKE)
                else -> Unit
            }
            val (above, below) = neighbours(candidate, pageLines, position)
            if (above == null || below == null) return@buildSet
            val aboveKind = kind(above.raw)
            val belowKind = kind(below.raw)
            enclosure(aboveKind, belowKind)?.let(::add)
            if (aboveKind == LineKind.WEAK_PERSON && belowKind == LineKind.ADDRESS) {
                val next = neighbours(listOf(below), pageLines, pageLines.indexOf(below)).second
                if (next != null && kind(next.raw) == LineKind.ADDRESS) add(TitleBlockReason.ADDRESS_LIKE)
            }
        }

    /** The lines right above and below [candidate]; see the class comment. */
    fun neighbours(
        candidate: List<OcrTextLine>,
        pageLines: List<OcrTextLine>,
        position: Int
    ): Pair<OcrTextLine?, OcrTextLine?> {
        val box = candidate.mapNotNull { it.bounds }.takeIf { it.size == candidate.size }?.let(::union)
            ?: return pageLines.getOrNull(position - 1) to pageLines.getOrNull(position + candidate.size)
        val others = pageLines.filter { line -> line !in candidate && line.bounds?.let { overlapsHorizontally(it, box) } == true }
        val above = others
            .filter { centre(it.bounds!!) < centre(box) && isClose(it.bounds!!, box) }
            .maxByOrNull { centre(it.bounds!!) }
        val below = others
            .filter { centre(it.bounds!!) > centre(box) && isClose(it.bounds!!, box) }
            .minByOrNull { centre(it.bounds!!) }
        return above to below
    }

    fun kind(raw: String): LineKind {
        val key = NamingTextKeys.dictionaryKey(raw)
        val masked = OcrStructuralSignals.withoutDates(raw)
        return when {
            isRecipientLabel(raw) -> LineKind.RECIPIENT_LABEL
            OcrStructuralSignals.isPaymentText(masked) || PAYMENT_MARKERS.containsMatchIn(key) -> LineKind.PAYMENT
            isAddress(key, masked) -> LineKind.ADDRESS
            OcrStructuralSignals.hasAmount(masked) -> LineKind.AMOUNT
            OcrStructuralSignals.isDenseLine(masked) -> LineKind.TABLE_ROW
            OcrStructuralSignals.hasDate(raw) || masked != raw -> LineKind.DATE
            else -> personKind(raw)
        }
    }

    /**
     * A weak name shape (capitals, an initial) above the candidate refuses it
     * only when the address below continues on the next line: a recipient
     * block, not a firm header over a one-line address (slice 8c follow-up).
     */
    private fun personKind(raw: String): LineKind {
        if (PersonNameShape.looksLikeInstitutionName(raw) || DocumentTitleVocabulary.hasFamilyWord(raw)) return LineKind.OTHER
        return when (PersonNameShape.strength(raw)) {
            PersonNameShape.Strength.STRONG -> LineKind.PERSON
            PersonNameShape.Strength.WEAK -> LineKind.WEAK_PERSON
            PersonNameShape.Strength.NONE -> LineKind.OTHER
        }
    }

    fun isRecipientLabel(raw: String): Boolean {
        val key = NamingTextKeys.dictionaryKey(raw).trimEnd(':', ' ')
        return RECIPIENT_LABELS.matches(key)
    }

    /**
     * Data on both sides that reads as one context: a person or address above
     * and an address below (a recipient block), address above and below, a
     * payment line with a payment line or amount, or table rows on both sides.
     */
    private fun enclosure(above: LineKind, below: LineKind): TitleBlockReason? = when {
        below == LineKind.ADDRESS && above in ADDRESS_HEADS -> TitleBlockReason.ADDRESS_LIKE
        above in PAYMENT_KINDS && below in PAYMENT_KINDS && LineKind.PAYMENT in setOf(above, below) ->
            TitleBlockReason.PAYMENT_TERMS
        above in TABLE_KINDS && below in TABLE_KINDS -> TitleBlockReason.TABLE_LIKE
        else -> null
    }

    private fun isAddress(key: String, masked: String): Boolean {
        val spaced = key.replace(LIST_PUNCTUATION, " ").replace("ß", "ss")
        val words = spaced.split(' ')
        val hasStreet = ADDRESS_MARKERS.containsMatchIn(spaced) ||
            (masked.any(Char::isDigit) && words.any { word -> STREET_COMPOUND_ENDINGS.any { word.length > it.length && word.endsWith(it) } })
        return hasStreet || POSTAL_WITH_TOWN.containsMatchIn(masked)
    }

    private fun union(boxes: List<OcrRelativeBounds>) = OcrRelativeBounds(
        left = boxes.minOf { it.left },
        top = boxes.minOf { it.top },
        right = boxes.maxOf { it.right },
        bottom = boxes.maxOf { it.bottom }
    )

    private fun centre(box: OcrRelativeBounds): Float = (box.top + box.bottom) / 2

    private fun overlapsHorizontally(a: OcrRelativeBounds, b: OcrRelativeBounds): Boolean =
        minOf(a.right, b.right) > maxOf(a.left, b.left)

    private fun isClose(line: OcrRelativeBounds, box: OcrRelativeBounds): Boolean {
        val lineHeights = ((line.bottom - line.top) + (box.bottom - box.top)) / 2
        return kotlin.math.abs(centre(line) - centre(box)) <= MAX_CENTRE_GAP * lineHeights
    }

    /**
     * Centre distance, in average line-box heights, beyond which a line is a
     * separate block. OCR boxes hug the glyphs, so consecutive lines at a
     * generous 1.7 line spacing sit about 2 box heights apart (image smoke,
     * slice 8c); a blank line at 1.2 spacing puts them about 2.8 apart.
     */
    private const val MAX_CENTRE_GAP = 2.5f

    /**
     * `Harrow Lane, Testbury`: the street word is followed by a comma, not a
     * space. The dictionary key keeps `ß`, so `Musterstraße` is spelt out
     * before the street words are matched.
     */
    private val LIST_PUNCTUATION = Regex("[,;]")

    private val ADDRESS_HEADS = setOf(LineKind.PERSON, LineKind.ADDRESS, LineKind.RECIPIENT_LABEL)
    private val PAYMENT_KINDS = setOf(LineKind.PAYMENT, LineKind.AMOUNT)
    private val TABLE_KINDS = setOf(LineKind.TABLE_ROW, LineKind.AMOUNT)

    /** A postal code followed by a place name: `00-950 Nowe`, `12345 Neufeld`, `2011 AB`, `TB1 2XY` is not covered. */
    private val POSTAL_WITH_TOWN = Regex("""\b(?:\d{2}-\d{3}|\d{4}-\d{3}|\d{4,5})\s+\p{Lu}""")

    /** Street compounds in dictionary-key form (`lindenweg`, `musterstrasse`, `kerkstraat`). */
    private val STREET_COMPOUND_ENDINGS = setOf("strasse", "weg", "platz", "gasse", "allee", "straat", "laan", "plein", "steeg")

    val RECIPIENT_LABELS = Regex(
        "^(?:bill to|ship to|to|recipient|customer|nabywca|odbiorca|adresat|platnik|" +
            "rechnungsempfanger|empfanger|an|kunde|cliente|destinatario|client|destinataire|" +
            "klant|ontvanger|geadresseerde)$"
    )
    val ADDRESS_MARKERS = Regex(
        "(?:^|\\s)(?:ul\\.|al\\.|os\\.|street|st\\.|road|rd\\.|avenue|lane|strasse|str\\.|platz|weg|" +
            "rue|avenue|boulevard|calle|avenida|plaza|via|viale|piazza|rua|travessa|straat|laan|plein)(?:\\s|$)"
    )
    val PAYMENT_MARKERS = Regex(
        "\\b(?:do zaplaty|termin platnosci|amount due|payable|payment terms|zahlbar|zu zahlen|zahlungsziel|" +
            "a pagar|plazo de pago|a payer|conditions de paiement|da pagare|te betalen|betaaltermijn|iban)\\b"
    )
}
