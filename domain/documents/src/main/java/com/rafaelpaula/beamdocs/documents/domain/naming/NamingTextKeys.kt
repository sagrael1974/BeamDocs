package com.rafaelpaula.beamdocs.documents.domain.naming

import java.text.Normalizer
import java.util.Locale

/**
 * The three text forms of a naming candidate (OCR naming quality plan, slice 3).
 *
 * Only [display] is ever shown. [matchKey] compares candidates with each other;
 * [dictionaryKey] additionally drops diacritics and is reserved for matching
 * closed OCR dictionaries, never for display or for equating folder names. This
 * is plain lowercase, not full Unicode case folding.
 */
internal object NamingTextKeys {

    /** NFC and single spaces; accents and original spelling stay. */
    fun display(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFC)
            .replace(WHITESPACE, " ")
            .trim()

    /** NFKC → `lowercase(Locale.ROOT)` → single spaces → trim. */
    fun matchKey(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(WHITESPACE, " ")
            .trim()

    /** [matchKey] without combining marks and with `ł` as `l`: closed dictionaries only. */
    fun dictionaryKey(value: String): String =
        Normalizer.normalize(matchKey(value), Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .replace('ł', 'l')

    private val WHITESPACE = Regex("\\s+")
    private val COMBINING_MARKS = Regex("\\p{Mn}+")
}
