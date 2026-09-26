package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

/**
 * The text signals behind the structural segment types. [OcrStructuralSegmenter]
 * classifies blocks with them; [DocumentTitleCandidateExtractor] asks the same
 * questions of the lines around a title candidate (OCR naming quality plan,
 * slice 8b), so both read one definition.
 */
internal object OcrStructuralSignals {

    /** An IBAN, or a payment word together with an amount or currency. */
    fun isPaymentText(text: String): Boolean {
        val lower = text.lowercase()
        return IBAN_REGEX.containsMatchIn(text) ||
            (PAYMENT_CUES.any { lower.contains(it) } && CURRENCY_REGEX.containsMatchIn(text))
    }

    /** A street word or a postal-code shape. */
    fun hasAddressCue(text: String): Boolean {
        val lower = text.lowercase()
        return ADDRESS_CUES.any { lower.contains(it) } || POSTAL_CODE_REGEX.containsMatchIn(text)
    }

    /** A line of a table: several numbers, or an amount or currency. */
    fun isDenseLine(line: String): Boolean =
        NUMBER_TOKEN_REGEX.findAll(line).count() >= MIN_TABLE_NUMBER_TOKENS ||
            CURRENCY_REGEX.containsMatchIn(line)

    /** An amount: a number with two decimals, or a currency word. */
    fun hasAmount(text: String): Boolean = CURRENCY_REGEX.containsMatchIn(text)

    /** A full date or a month-year stamp. */
    fun hasDate(text: String): Boolean = DATE_REGEX.containsMatchIn(text)

    /**
     * [text] with dates and month-year stamps blanked out, and a bare year
     * (19xx, 20xx) too when the line reads as a date or a period: it carries a
     * date, a date or year word, or a Polish `r.` after the year. A
     * four-digit number without that context stays, so an address whose
     * postal code falls in the year range keeps its evidence. Only the title
     * rule uses this; the segmenter classifies the unmasked text.
     */
    fun withoutDates(text: String): String {
        val yearContext = hasDate(text) || YEAR_WITH_SUFFIX.containsMatchIn(text) ||
            YEAR_CONTEXT_WORD.containsMatchIn(foldDiacritics(text.lowercase()))
        val masked = DATE_REGEX.replace(text, " ")
        return if (yearContext) BARE_YEAR.replace(masked, " ") else masked
    }

    private fun foldDiacritics(value: String): String =
        java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .replace('ł', 'l')

    private const val MIN_TABLE_NUMBER_TOKENS = 2

    private val DATE_REGEX = Regex(
        """\b\d{1,4}[-/.]\d{1,2}[-/.]\d{1,4}\b|\b\d{1,2}[-/.](?:19|20)\d{2}\b|\b(?:19|20)\d{2}[-/.]\d{1,2}\b"""
    )
    private val BARE_YEAR = Regex("""\b(?:19|20)\d{2}\b""")
    private val YEAR_WITH_SUFFIX = Regex("""\b(?:19|20)\d{2}\s?r\.""")
    private val COMBINING_MARKS = Regex("\\p{Mn}+")

    /** Date, year and period words in eight languages, lowercase without diacritics; `jahr` and `jaar` also end compounds. */
    private val YEAR_CONTEXT_WORD = Regex(
        "\\b(?:rok|roku|okres|data|year|period|date|dated|fiscal|jahr|zeitraum|datum|ano|periodo|ejercicio|fecha|" +
            "annee|periode|exercice|anno|esercizio|exercicio|jaar)\\b|\\p{L}+(?:jahr|jaar)\\b"
    )

    private val PAYMENT_CUES = listOf(
        "iban", "account", "konto", "rachunek", "payment", "payable",
        "przelew", "zaplaty", "zahlung", "bank transfer"
    )
    private val ADDRESS_CUES = listOf(
        "street", "strasse", "str.", "ul.", "al.", "avenue", "road", "platz"
    )
    private val CURRENCY_REGEX = Regex("""(?i)(\b\d+[.,]\d{2}\b|\b(pln|eur|usd|gbp|zloty|euro)\b)""")
    private val IBAN_REGEX = Regex("""(?i)\b[A-Z]{2}\d{2}[A-Z0-9 ]{8,}\b""")
    private val NUMBER_TOKEN_REGEX = Regex("""\b\d{2,}\b""")
    private val POSTAL_CODE_REGEX = Regex("""\b(\d{2}-\d{3}|\d{5}|\d{4,5})\b""")
}
