package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import java.text.Normalizer
import java.util.Locale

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

    private fun isIdentifier(value: String): Boolean =
        IDENTIFIER.matches(value) && value.any(Char::isDigit)

    /** A marker ending in a symbol (`nr.`, `#`, `n°`) may touch the identifier; a word marker may not. */
    private fun String.startsWithMarker(marker: String): Boolean =
        this == marker ||
            startsWith("$marker ") ||
            startsWith("$marker:") ||
            (!marker.last().isLetter() && startsWith(marker))

    private fun String.trimLabelSeparator(): String = trimStart(' ', ':').trimStart()

    /**
     * NFKC, lowercase, single spaces, and diacritics removed: the list below is
     * a closed OCR dictionary, where the accent-free key is an extra match key.
     */
    private fun matchKey(value: String): String =
        Normalizer.normalize(
            Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT),
            Normalizer.Form.NFD
        )
            .replace(Regex("\\p{Mn}+"), "")
            .replace('ł', 'l')
            .replace(Regex("\\s+"), " ")
            .trim()

    private val IDENTIFIER = Regex("[\\p{L}\\p{N}/._-]{1,24}")

    /** Longest first, so `faktura vat` wins over `faktura`. */
    private val labels = listOf(
        // English
        "invoice", "tax invoice", "vat invoice", "receipt", "bill", "contract", "agreement", "document",
        // Polish
        "faktura", "faktura vat", "paragon", "paragon fiskalny", "rachunek", "umowa", "dokument",
        // German
        "rechnung", "quittung", "kassenbon", "beleg", "vertrag",
        // Spanish
        "factura", "factura simplificada", "recibo", "contrato", "documento",
        // French
        "facture", "recu", "ticket", "ticket de caisse", "contrat",
        // Italian
        "fattura", "ricevuta", "scontrino", "scontrino fiscale", "contratto",
        // Portuguese
        "fatura", "fatura-recibo",
        // Dutch
        "factuur", "kassabon", "bon", "overeenkomst"
    ).distinct().sortedByDescending(String::length)

    private val markers = listOf(
        "no.", "no", "nr.", "nr", "number", "numer", "nummer", "num.", "num", "numero", "n.", "n°", "n.o", "#"
    ).sortedByDescending(String::length)
}
