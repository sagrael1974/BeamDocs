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

    private const val MIN_TABLE_NUMBER_TOKENS = 2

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
