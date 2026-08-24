package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.KnownIssuerOverrides
import java.text.Normalizer
import java.util.Locale

const val NO_ISSUER_KEY = "__NONE__"
const val NO_TITLE_KEY = "__NONE__"

object CorrectionMemoryKeyNormalizer {

    private val suffixes = listOf(
        "SP Z O O", "S A", "SA", "BANK POLSKA", "SPOLKA Z O O"
    )
    private val organizationHints = setOf(
        "BANK", "MED", "MEDICAL", "SP", "ZOO", "CORP", "GMBH", "LTD", "LLC",
        "INC", "AG", "KG", "BV", "NV", "SAS", "SARL", "GROUP", "INSURANCE"
    )
    private val titleStopWords = setOf(
        "FAKTURA", "INVOICE", "RECEIPT", "PARAGON", "RACHUNEK", "CONTRACT",
        "UMOWA", "TAX", "PODATEK", "BANK", "STATEMENT", "AUSZUG", "RECHNUNG",
        "EUR", "PLN", "USD", "GBP"
    )
    private val documentTitleTokens = setOf(
        "MANDAT", "FAKTURA", "INVOICE", "RECEIPT", "PARAGON", "RACHUNEK",
        "UMOWA", "CONTRACT", "PISMO", "LETTER", "DECYZJA", "BESCHEID",
        "RECHNUNG"
    )
    private val institutionTitleTokens = setOf(
        "ZTM", "AOK", "DHL", "IKEA", "FINANZAMT", "URZAD", "AMT"
    )

    fun normalizeIssuer(issuer: String?): String {
        if (issuer.isNullOrBlank()) return NO_ISSUER_KEY

        var normalized = issuer
            .trim()
            .uppercase(Locale.ROOT)
            .removeDiacritics()
            .replace(Regex("[^A-Z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        KnownIssuerOverrides.canonicalizeBankIssuer(normalized)?.let { return it }
        if (normalized.contains("PANDA MED")) return "PANDA MED"

        suffixes.forEach { suffix ->
            if (normalized.endsWith(suffix)) {
                normalized = normalized.removeSuffix(suffix).trim()
            }
        }

        if (looksLikePersonName(normalized)) return NO_ISSUER_KEY

        return normalized.takeIf { it.isNotBlank() } ?: NO_ISSUER_KEY
    }

    fun normalizeType(type: String?): String? {
        return type?.trim()?.uppercase(Locale.ROOT)
    }

    fun normalizeTitlePattern(title: String?): String {
        val normalized = title
            ?.trim()
            ?.uppercase(Locale.ROOT)
            ?.removeDiacritics()
            ?.replace(Regex("[A-Z]{2}\\d{2}[A-Z0-9]{10,30}"), " ")
            ?.replace(Regex("\\b\\d{1,4}([./-]\\d{1,2}){1,2}\\b"), " ")
            ?.replace(Regex("\\b\\d+([,.]\\d{2})?\\s?(EUR|PLN|USD|GBP)?\\b"), " ")
            ?.replace(Regex("[^A-Z ]"), " ")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?: return NO_TITLE_KEY

        val rawTokens = normalized
            .split(" ")
            .filter { token -> token.length >= 3 }
            .take(4)

        if (hasPersonLikeTitleTail(rawTokens)) return NO_TITLE_KEY
        if (hasDocumentInstitutionPair(rawTokens)) {
            return rawTokens.joinToString(" ")
        }

        val tokens = rawTokens
            .filter { token ->
                token !in titleStopWords
            }

        if (looksLikePersonName(tokens.joinToString(" "))) return NO_TITLE_KEY

        return tokens.joinToString(" ").takeIf { it.isNotBlank() } ?: NO_TITLE_KEY
    }

    private fun hasDocumentInstitutionPair(tokens: List<String>): Boolean =
        tokens.any { it in documentTitleTokens } &&
            tokens.any { it in institutionTitleTokens || it in organizationHints }

    private fun hasPersonLikeTitleTail(tokens: List<String>): Boolean {
        if (tokens.size < 3) return false
        return tokens
            .indices
            .any { index ->
                tokens[index] in documentTitleTokens &&
                    looksLikePersonName(tokens.drop(index + 1).joinToString(" "))
            }
    }

    private fun looksLikePersonName(value: String): Boolean {
        val tokens = value.split(" ").filter { it.isNotBlank() }
        if (tokens.size !in 2..3) return false
        if (tokens.any { it in organizationHints }) return false
        if (tokens.any { token -> token.any(Char::isDigit) }) return false
        return tokens.all { looksLikePersonNameToken(it) }
    }

    private fun looksLikePersonNameToken(token: String): Boolean =
        token.length in 3..20 && token.all { it in 'A'..'Z' }

    private fun String.removeDiacritics(): String {
        val normalized = Normalizer.normalize(this, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("\u0141", "L")
            .replace("\u0142", "l")
    }
}
