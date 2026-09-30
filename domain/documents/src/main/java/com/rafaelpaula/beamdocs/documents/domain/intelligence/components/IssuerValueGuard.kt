package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import java.text.Normalizer
import java.util.Locale

/**
 * The single issuer-value validation shared by [IssuerExtractor] and the layout-aware
 * `IssuerFieldExtractor`.
 *
 * A header line with payment terms ("Zahlbar innerhalb 14 Tagen", "Termin płatności: 14 dni",
 * "Payment terms: net 30") is never an issuer, however well it scores on layout.
 *
 * Phrases are matched on word boundaries, never as bare substrings, so names such as
 * "Zahlungsverkehr GmbH" or "Przelewy24" stay valid. The due-date detector keeps its own phrase
 * list on purpose: it derives reminder dates, and changing naming vocabulary must not move it.
 */
internal object IssuerValueGuard {

    fun isPaymentTerm(value: String): Boolean {
        val normalized = normalize(value)
        return PAYMENT_TERM_PATTERNS.any { it.containsMatchIn(normalized) }
    }

    /** A page counter (`Page 1 of 2`, `Strona 1 z 1`, `Seite 1 von 1`) is layout, never an issuer. */
    fun isPageNumber(value: String): Boolean = PAGE_NUMBER.matches(normalize(value).trim())

    /**
     * A label that introduces the recipient (`Nabywca`, `Bill to:`, `Empfänger`) names nobody, least
     * of all the issuer. One definition with the title rule ([TitleLocalContext.isRecipientLabel]).
     */
    fun isRecipientLabel(value: String): Boolean = TitleLocalContext.isRecipientLabel(value)

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .replace('ł', 'l')
            .replace("ß", "ss")
            .replace(WHITESPACE, " ")

    private val COMBINING_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val PAGE_NUMBER = Regex(
        "^(?:page|strona|str\\.?|seite|s\\.|pagina|pag\\.?|blad|blz\\.?)\\s*\\d{1,3}\\s*" +
            "(?:of|z|ze|von|sur|de|di|van|/)\\s*\\d{1,3}$"
    )
    private val WHITESPACE = Regex("\\s+")

    private val PAYMENT_TERM_PATTERNS = listOf(
        // Polish
        "termin (?:platnosci|zaplaty)",
        "(?:forma|sposob|warunki) (?:platnosci|zaplaty)",
        "platne (?:w ciagu|w terminie|do|przelewem|gotowka)",
        "zaplata (?:w ciagu|w terminie|do|przelewem)",
        "przelewem",
        // German
        "zahlbar",
        "zahlungs(?:ziel|bedingungen|frist|termin|art)",
        "ohne abzug",
        "skonto",
        "f(?:a|ae)llig\\w*",
        // English
        "payment (?:terms?|due|method)",
        "payable",
        "due (?:within|on receipt|upon receipt|by)",
        "net ?\\d{1,3}",
        "within \\d{1,3} days",
        "\\d{1,3} days net"
    ).map { Regex("\\b$it\\b") }
}
