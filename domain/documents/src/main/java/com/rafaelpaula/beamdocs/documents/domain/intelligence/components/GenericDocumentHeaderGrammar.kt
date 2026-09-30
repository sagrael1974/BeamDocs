package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.naming.NamingTextKeys

/**
 * Closed grammar of generic document headers such as `Faktura VAT`,
 * `Invoice no. 12/2026` or `Rechnung 2026-17`. A header that matches says only
 * what kind of document it is, so it never becomes a concrete title: the name
 * falls through to the issuer or the type label.
 *
 * The match covers the whole header. A label followed by any other word, as in
 * `Faktura za montaż kuchni`, is not generic. A label with a number marker whose
 * identifier does not parse is [HeaderClass.BROKEN_NUMBER]: it is neither a
 * generic header nor a trustworthy concrete title.
 */
internal object GenericDocumentHeaderGrammar {

    enum class HeaderClass {
        NOT_GENERIC,
        GENERIC,
        BROKEN_NUMBER
    }

    fun classify(header: String): HeaderClass {
        val key = matchKey(header)
        if (key.isEmpty()) return HeaderClass.NOT_GENERIC
        val label = labels.firstOrNull { key == it || key.startsWith("$it ") || key.startsWith("$it:") }
            ?: return HeaderClass.NOT_GENERIC
        val rest = key.removePrefix(label).trimLabelSeparator()
        if (rest.isEmpty()) return HeaderClass.GENERIC
        if (isIdentifier(rest)) return HeaderClass.GENERIC

        val marker = markers.firstOrNull { rest.startsWithMarker(it) }
            ?: return HeaderClass.NOT_GENERIC
        val identifier = rest.removePrefix(marker).trimLabelSeparator()
        return if (isIdentifier(identifier)) HeaderClass.GENERIC else HeaderClass.BROKEN_NUMBER
    }

    /**
     * The words of [header] in front of its closing document number, or null when the header does
     * not end in one (plan R3a). Whether those words are a title is the title rules' business; a
     * core that is a generic label (`Faktura VAT nr FV/12/2026`) still [classify]s as generic.
     *
     * The number is cut whole or not at all. It is the last word of the line, one identifier of
     * this grammar, and something in the line must say it is a number:
     * - a number marker in front of it (`nr KOR/27/2026`, `No. 17`) or touching it (`#4711`,
     *   `Nr.12`);
     * - a number-label compound in front of it (`Kundennummer 204815937K`), cut together with
     *   the connector that leads to it (`zur Kundennummer ...`).
     *
     * A word with a digit and nothing that marks it (`PIT-37`, `B2B`, `W-8BEN`, a year, a date, a
     * period, a bare reference) is title or field text, never a number to cut: its shape alone
     * does not tell. A marker or label with a colon (`Nr.: 4711`) writes a field. Nothing is cut
     * either when a digit, a marker or a number label would stay in the core: then the number
     * spans several words or the line is a field, and the line keeps its digits.
     */
    fun coreBeforeNumber(header: String): String? {
        val words = NamingTextKeys.display(header).split(' ')
        val last = matchKey(words.last())
        val before = words.getOrNull(words.size - 2)
        val core = when {
            isIdentifier(last) && before != null && isMarker(before) -> words.dropLast(2)
            isIdentifier(last) && before != null && !before.endsWith(':') && isNumberLabelCompound(before) ->
                words.dropLast(2).let { rest ->
                    if (TitleCandidateRefusals.endsOnConnector(rest.joinToString(" "))) rest.dropLast(1) else rest
                }
            markers.any { !it.last().isLetter() && last.startsWith(it) && isIdentifier(last.removePrefix(it)) } ->
                words.dropLast(1)
            else -> return null
        }
        if (core.isEmpty() || core.any { word -> word.any(Char::isDigit) || isNumberLabel(word) }) return null
        return core.joinToString(" ")
    }

    /** A marker with a colon (`Nr.: 4711`) writes a field, not a heading, and is not one here. */
    private fun isMarker(word: String): Boolean = matchKey(word) in markers

    /** A word that labels a number rather than names a document: a marker or a `-nummer` compound. */
    private fun isNumberLabel(word: String): Boolean =
        isNumberLabelCompound(word) || matchKey(word).split(NON_LETTER).any { it in numberLabelWords }

    /**
     * A compound that names the number it introduces (`Kundennummer`, `Aktenzeichen`). Only such a
     * label, or a marker, lets a number be cut; a loose word (`ref`, `id`, `code`) more often
     * points at another document from a body line (`Factura domiciliada ref 2026-55`).
     */
    private fun isNumberLabelCompound(word: String): Boolean =
        matchKey(word).split(NON_LETTER).any { part ->
            numberLabelEndings.any { part.length > it.length && part.endsWith(it) }
        }

    private fun isIdentifier(value: String): Boolean =
        IDENTIFIER.matches(value) && value.any(Char::isDigit)

    /** A marker ending in a symbol (`nr.`, `#`, `n°`) may touch the identifier; a word marker may not. */
    private fun String.startsWithMarker(marker: String): Boolean =
        this == marker ||
            startsWith("$marker ") ||
            startsWith("$marker:") ||
            (!marker.last().isLetter() && startsWith(marker))

    private fun String.trimLabelSeparator(): String = trimStart(' ', ':').trimStart()

    /** The list below is a closed OCR dictionary, so it matches on the accent-free key. */
    private fun matchKey(value: String): String = NamingTextKeys.dictionaryKey(value)

    private val IDENTIFIER = Regex("[\\p{L}\\p{N}/._-]{1,24}")
    private val NON_LETTER = Regex("[^\\p{L}]+")

    /** Number labels in dictionary-key form: whole words, and endings of compounds. */
    private val numberLabelWords = setOf(
        "no", "nr", "num", "number", "numer", "numeru", "nummer", "numero", "n", "id", "ref", "code", "kod", "zeichen",
        "kenmerk"
    )
    private val numberLabelEndings = listOf("nummer", "number", "zeichen", "code", "kode", "referenz", "reference")

    /** Longest first, so `faktura vat` wins over `faktura`. */
    private val labels = listOf(
        // English
        "invoice", "tax invoice", "vat invoice", "receipt", "bill", "contract", "agreement", "document",
        "policy", "insurance policy",
        // Polish
        "faktura", "faktura vat", "paragon", "paragon fiskalny", "rachunek", "umowa", "dokument", "polisa",
        // German
        "rechnung", "quittung", "kassenbon", "beleg", "vertrag", "police", "versicherungspolice",
        "versicherungsschein",
        // Spanish
        "factura", "factura simplificada", "recibo", "contrato", "documento", "poliza",
        // French
        "facture", "recu", "ticket", "ticket de caisse", "contrat", "police d'assurance",
        // Italian
        "fattura", "ricevuta", "scontrino", "scontrino fiscale", "contratto", "polizza",
        // Portuguese
        "fatura", "fatura-recibo", "apolice",
        // Dutch
        "factuur", "kassabon", "bon", "overeenkomst", "polis"
    ).distinct().sortedByDescending(String::length)

    private val markers = listOf(
        "no.", "no", "nr.", "nr", "number", "numer", "nummer", "num.", "num", "numero", "n.", "n°", "n.o", "#"
    ).sortedByDescending(String::length)
}
