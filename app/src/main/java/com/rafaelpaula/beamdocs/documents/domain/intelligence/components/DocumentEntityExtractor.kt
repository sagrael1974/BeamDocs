package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import javax.inject.Inject

class DocumentEntityExtractor @Inject constructor() {

    fun extract(text: TextCleaner.CleanedText, type: DocumentType): DocumentEntities {
        val normalizedText = text.matchingReady
        val casedText = text.extractionReady
        
        return DocumentEntities(
            issuer = extractIssuer(text),
            date = extractDate(normalizedText),
            amount = extractAmount(normalizedText),
            documentNumber = extractReference(type, casedText)
        )
    }

    private fun extractDate(text: String): String? {
        // ISO format: yyyy-MM-dd
        Regex("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b").find(text)?.let {
            return normalizeDate(it.groupValues[1], it.groupValues[2], it.groupValues[3])
        }

        // Common European format: dd.MM.yyyy
        Regex("\\b(\\d{1,2})[-/.](\\d{1,2})[-/.](20\\d{2})\\b").find(text)?.let {
            return normalizeDate(it.groupValues[3], it.groupValues[2], it.groupValues[1])
        }

        return null
    }

    private fun extractAmount(text: String): String? {
        // Pattern for amounts: 1.234,56 or 1234.56 followed by currency or typical labels
        val patterns = listOf(
            Regex("(?i)(?:total|suma|gesamtbetrag|betrag|razem|do zaplaty|amount)\\s*[:\\-]?\\s*([\\d.,]{1,12})\\s*(?:eur|pln|usd|gbp|chf|€|zł)?"),
            Regex("([\\d.,]{1,12})\\s*(?:eur|pln|usd|gbp|chf|€|zł)")
        )
        
        return patterns.asSequence()
            .mapNotNull { it.find(text)?.groupValues?.getOrNull(1) }
            .map { it.trim('.', ',', ' ') }
            .firstOrNull { it.length >= 2 }
    }

    private fun extractReference(type: DocumentType, text: String): String? {
        val patterns = when (type) {
            DocumentType.INVOICE -> listOf(
                Regex("(?i)\\b(?:faktura|invoice|rechnung)\\s*(?:vat)?\\s*(?:nr\\.?|no\\.?|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})"),
                Regex("(?i)\\b(?:nr\\.?|no\\.?|number)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            DocumentType.CONTRACT -> listOf(
                Regex("(?i)\\b(?:umowa|contract|agreement|vertrag)\\s*(?:nr\\.?|no\\.?|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            DocumentType.INSURANCE -> listOf(
                Regex("(?i)\\b(?:polisa|policy|versicherungsschein)\\s*(?:nr\\.?|no\\.?|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            else -> listOf(
                Regex("(?i)\\b(?:nr\\.?|no\\.?|number|ref\\.?|reference)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
        }

        return patterns.asSequence()
            .mapNotNull { it.find(text)?.groupValues?.getOrNull(1) }
            .map { it.trim('.', '-', '_', '/', ' ') }
            .firstOrNull { it.length >= 2 && !it.equals("vat", ignoreCase = true) }
    }

    private fun extractIssuer(text: TextCleaner.CleanedText): String? {
        // Look at the first few lines of the original (cased) text
        return text.rawLines
            .filter { it.length in 3..60 }
            .take(15) // First 15 lines
            .filterNot { isNoise(it.lowercase()) }
            .maxByOrNull { scoreIssuer(it) }
            ?.replace(Regex("(?i)^(seller|vendor|sprzedawca|wystawca|issuer|firma|company)\\s*:?\\s*"), "")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
    }

    private fun isNoise(line: String): Boolean {
        val noise = listOf(
            "faktura", "invoice", "rechnung", "receipt", "paragon", "quittung", "beleg",
            "total", "suma", "razem", "betrag", "amount", "date", "datum", "data",
            "nip", "tax id", "iban", "bic", "konto", "phone", "email", "www.",
            "versicherung", "ubezpieczenie", "polisa", "insurance", "policy", "vertrag", "contract"
        )
        return noise.any { line.contains(it) } || line.count { it.isDigit() } > line.length / 2
    }

    private fun scoreIssuer(line: String): Int {
        var score = 0
        // More uppercase = likely a brand/header
        score += line.count { it.isUpperCase() } * 2
        
        if (line.contains(Regex("(?i)\\b(gmbh|sp\\. z o\\.o|s\\.a\\.|ltd|ag|kg|ug)\\b"))) score += 10
        if (line.count { it.isLetter() } > 5) score += 2
        
        // Penalize lines with too many numbers or special chars
        if (line.contains(Regex("[@:/]"))) score -= 5
        
        return score
    }

    private fun normalizeDate(year: String, month: String, day: String): String? {
        val m = month.toIntOrNull() ?: return null
        val d = day.toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return "%s-%02d-%02d".format(year, m, d)
    }
}
