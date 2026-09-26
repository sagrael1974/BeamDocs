package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import java.text.Normalizer
import java.util.Locale

internal object ReceiptQualityGuards {
    const val FISCAL_RECEIPT_CONTEXT_EVIDENCE = "fiscal_receipt_context"

    fun hasStrongReceiptContext(text: OcrDocumentText): Boolean {
        val normalizedText = normalizeForContains(text.matchingReady)
        val tokens = text.rawLines
            .flatMap(::normalizedTokens)
            .toSet()

        if ("paragon fiskalny" in normalizedText) return true

        val signals = listOf(
            "paragon" in tokens,
            "nip" in tokens,
            "ptu" in tokens || "vat" in tokens,
            tokens.any { it in TOTAL_TOKENS },
            tokens.any { it in PAYMENT_TOKENS },
            hasSalesLineItemShape(text.rawLines)
        )

        return signals.count { it } >= MIN_STRONG_RECEIPT_SIGNALS
    }

    fun hasFiscalReceiptPhrase(text: OcrDocumentText): Boolean =
        "paragon fiskalny" in normalizeForContains(text.matchingReady)

    fun isBlockedReceiptIssuer(value: String): Boolean {
        val tokens = normalizedTokens(value)
        if (tokens.isEmpty()) return false

        val joined = tokens.joinToString(" ")
        return joined in BLOCKED_ISSUER_PHRASES ||
            tokens.any { it in BLOCKED_ISSUER_TOKENS }
    }

    private fun hasSalesLineItemShape(lines: List<String>): Boolean =
        lines.any { line ->
            val tokens = normalizedTokens(line)
            val hasMoney = MONEY_REGEX.containsMatchIn(line)
            val hasQuantityOrTaxMarker = tokens.any { it in setOf("x", "szt", "ilosc", "ptu", "vat") }
            hasMoney && (hasQuantityOrTaxMarker || tokens.size in 2..8)
        }

    private fun normalizedTokens(value: String): List<String> =
        normalizeForContains(value)
            .uppercase(Locale.US)
            .split(Regex("[^A-Z0-9]+"))
            .filter { it.isNotBlank() }

    private fun normalizeForContains(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("(?i)\\bp\\s*\\.\\s*t\\s*\\.\\s*u\\b"), "PTU")
            .replace("Ĺ‚", "l")
            .replace("Ĺ", "L")
            .lowercase(Locale.US)
            .replace(Regex("\\s+"), " ")
            .trim()

    private const val MIN_STRONG_RECEIPT_SIGNALS = 3

    private val MONEY_REGEX = Regex("""\b\d+[,.]\d{2}\b""")

    private val TOTAL_TOKENS = setOf("suma", "razem", "total", "summe", "gesamt")

    private val PAYMENT_TOKENS = setOf("karta", "gotowka", "cash", "card")

    private val BLOCKED_ISSUER_TOKENS = setOf(
        "RABAT",
        "NIP",
        "PARAGON",
        "FISKALNY",
        "SUMA",
        "RAZEM",
        "PTU",
        "VAT",
        "KARTA",
        "GOTOWKA",
        "SPRZEDAZ",
        "OPODATKOWANA",
        "OPODATKOWANY",
        "OPODATKOWANE",
        "SPOPA",
        "RECEIPT",
        "KASSENBON",
        "KASSENZETTEL",
        "QUITTUNG",
        "TIQUE",
        "SCONTRINO",
        "TALAO",
        "KASSABON",
        "BONNETJE"
    )

    private val BLOCKED_ISSUER_PHRASES = setOf(
        "PARAGON FISKALNY",
        "TICKET DE CAISSE",
        "TICKET DE COMPRA",
        "RECIBO DE COMPRA",
        "CUPOM FISCAL",
        "SPRZEDAZ OPODATKOWANA",
        "SP OP A"
    )
}
