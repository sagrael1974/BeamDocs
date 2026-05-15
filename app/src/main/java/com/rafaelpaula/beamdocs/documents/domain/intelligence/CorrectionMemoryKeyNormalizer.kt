package com.rafaelpaula.beamdocs.documents.domain.intelligence

import java.text.Normalizer
import java.util.Locale

const val NO_ISSUER_KEY = "__NONE__"
const val NO_TITLE_KEY = "__NONE__"

object CorrectionMemoryKeyNormalizer {

    private val SUFFIXES = listOf(
        "SP Z O O", "S A", "SA", "BANK POLSKA", "SPOŁKA Z O O"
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

        if (normalized.contains("BNP PARIBAS")) return "BNP PARIBAS"
        if (normalized.contains("PANDA MED")) return "PANDA MED"

        SUFFIXES.forEach { suffix ->
            if (normalized.endsWith(suffix)) {
                normalized = normalized.removeSuffix(suffix).trim()
            }
        }

        return normalized.takeIf { it.isNotBlank() } ?: NO_ISSUER_KEY
    }

    fun normalizeType(type: String?): String? {
        return type?.trim()?.uppercase(Locale.ROOT)
    }

    fun normalizeTitle(title: String?): String {
        return NO_TITLE_KEY
    }

    private fun String.removeDiacritics(): String {
        val normalized = Normalizer.normalize(this, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("Ł", "L")
            .replace("ł", "l")
    }
}
