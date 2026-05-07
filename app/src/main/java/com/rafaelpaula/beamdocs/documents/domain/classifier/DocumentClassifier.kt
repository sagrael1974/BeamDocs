package com.rafaelpaula.beamdocs.documents.domain.classifier

import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class DocumentClassifier @Inject constructor() {

    companion object {
        const val KEY_INVOICE = "invoice"
        const val KEY_CONTRACT = "contract"
        const val KEY_RECEIPT = "receipt"
        const val KEY_TAX = "tax"
        const val KEY_NOTE = "note"
        const val KEY_OTHER = "other"

        private val KEYWORDS_INVOICE = listOf("faktura", "invoice", "rechnung", "vat", "tax id", "nip")
        private val KEYWORDS_CONTRACT = listOf("umowa", "contract", "agreement", "stipulation", "vertrag")
        private val KEYWORDS_RECEIPT = listOf(
            "rachunek", "receipt", "paragon", "quittung", "beleg", "total", "suma",
            "oplata", "oplaty", "czynsz", "media", "zaliczka", "nieruchomosci",
            "mieszkanie", "zawiadomienie o wysokosci oplat", "do zaplaty"
        )
        private val KEYWORDS_TAX = listOf("podat", "tax", "steuer", "urzad skarbowy", "finanzamt", "tax office")
        private val KEYWORDS_NOTE = listOf("notatka", "note", "notiz")

        private const val MAX_SUGGESTED_NAME_LENGTH = 72

        private val COMPANY_SUFFIXES = listOf("gmbh", "sp. z o.o", "sp z oo", "s.a.", "ltd", "llc", "ag", "kg", "ug")
        private val COMPANY_NOISE = listOf(
            "faktura", "invoice", "rechnung", "vat", "receipt", "paragon", "quittung", "beleg",
            "total", "suma", "razem", "betrag", "amount", "date", "datum", "data",
            "zawiadomienie", "wysokosci oplat", "do zaplaty",
            "nip", "tax id", "iban", "bic", "konto", "telefon", "phone", "email", "www."
        )
    }

    fun classify(ocrText: String): String {
        val normalizedText = normalizeForMatching(ocrText)

        return when {
            KEYWORDS_INVOICE.any { normalizedText.contains(it) } -> KEY_INVOICE
            KEYWORDS_CONTRACT.any { normalizedText.contains(it) } -> KEY_CONTRACT
            KEYWORDS_RECEIPT.any { normalizedText.contains(it) } -> KEY_RECEIPT
            KEYWORDS_TAX.any { normalizedText.contains(it) } -> KEY_TAX
            KEYWORDS_NOTE.any { normalizedText.contains(it) } -> KEY_NOTE
            else -> KEY_OTHER
        }
    }

    fun suggestName(categoryKey: String, ocrText: String): String {
        val date = extractDate(ocrText) ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val parts = listOfNotNull(
            categoryLabel(categoryKey, ocrText),
            extractCompany(ocrText),
            extractReference(categoryKey, ocrText),
            date
        ).mapNotNull { sanitizeNamePart(it) }

        return parts
            .distinctBy { it.lowercase(Locale.US) }
            .joinToString(" ")
            .ifBlank { "Document $date" }
            .take(MAX_SUGGESTED_NAME_LENGTH)
            .trim('_', '-', ' ')
    }

    private fun extractDate(text: String): String? {
        Regex("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b").find(text)?.let {
            return normalizeDate(it.groupValues[1], it.groupValues[2], it.groupValues[3])
        }

        Regex("\\b(\\d{1,2})[-/.](\\d{1,2})[-/.](20\\d{2})\\b").find(text)?.let {
            return normalizeDate(it.groupValues[3], it.groupValues[2], it.groupValues[1])
        }

        return null
    }

    private fun extractCompany(text: String): String? {
        return text.lines()
            .map { it.trim() }
            .filter { it.length in 3..60 }
            .take(14)
            .filterNot(::isCompanyNoise)
            .maxByOrNull(::companyScore)
            ?.replace(Regex("\\s+"), " ")
            ?.replace(Regex("(?i)^(seller|vendor|sprzedawca|wystawca|issuer|firma|company)\\s*:?\\s*"), "")
            ?.trim()
            ?.takeIf { it.length >= 3 }
    }

    private fun extractReference(categoryKey: String, text: String): String? {
        val patterns = when (categoryKey) {
            KEY_INVOICE -> listOf(
                Regex("(?i)\\b(?:faktura|invoice|rechnung)\\s*(?:vat)?\\s*(?:nr\\.?|no\\.?|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})"),
                Regex("(?i)\\b(?:nr\\.?|no\\.?|number)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            KEY_CONTRACT -> listOf(
                Regex("(?i)\\b(?:umowa|contract|agreement|vertrag)\\s*(?:nr\\.?|no\\.?|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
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

    private fun categoryLabel(categoryKey: String, text: String): String {
        val lower = normalizeForMatching(text)
        val appLanguage = Locale.getDefault().language
        return when (categoryKey) {
            KEY_INVOICE -> when {
                appLanguage == "pl" && lower.contains("vat") -> "Faktura VAT"
                appLanguage == "pl" -> "Faktura"
                appLanguage == "de" -> "Rechnung"
                lower.contains("faktura") && lower.contains("vat") -> "Faktura VAT"
                lower.contains("faktura") -> "Faktura"
                lower.contains("rechnung") -> "Rechnung"
                else -> "Invoice"
            }
            KEY_CONTRACT -> when {
                appLanguage == "pl" -> "Umowa"
                appLanguage == "de" -> "Vertrag"
                lower.contains("umowa") -> "Umowa"
                lower.contains("vertrag") -> "Vertrag"
                else -> "Contract"
            }
            KEY_RECEIPT -> when {
                appLanguage == "pl" -> "Rachunek"
                appLanguage == "de" -> "Beleg"
                lower.contains("paragon") -> "Paragon"
                lower.contains("beleg") || lower.contains("quittung") -> "Beleg"
                else -> "Receipt"
            }
            KEY_TAX -> when {
                appLanguage == "pl" -> "Podatki"
                appLanguage == "de" -> "Steuern"
                lower.contains("steuer") || lower.contains("finanzamt") -> "Steuer"
                lower.contains("podat") || lower.contains("urzad") -> "Podatek"
                else -> "Tax"
            }
            KEY_NOTE -> when (appLanguage) {
                "pl" -> "Notatka"
                "de" -> "Notiz"
                else -> "Note"
            }
            else -> when (appLanguage) {
                "pl" -> "Dokument"
                "de" -> "Dokument"
                else -> "Document"
            }
        }
    }

    private fun companyScore(line: String): Int {
        val lower = normalizeForMatching(line)
        var score = 0
        if (line.any { it.isLetter() }) score += 4
        if (line.any { it.isUpperCase() }) score += 2
        if (COMPANY_SUFFIXES.any { lower.contains(it) }) score += 8
        if (line.count { it.isDigit() } == 0) score += 2
        if (line.length in 5..32) score += 2
        if (lower.contains("@") || lower.contains("www.")) score -= 6
        if (line.count { it.isDigit() } > line.length / 3) score -= 5
        return score
    }

    private fun isCompanyNoise(line: String): Boolean {
        val lower = normalizeForMatching(line)
        return COMPANY_NOISE.any { lower.contains(it) } ||
            lower.matches(Regex(".*\\b\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}\\b.*")) ||
            lower.matches(Regex(".*\\b20\\d{2}[-/.]\\d{1,2}[-/.]\\d{1,2}\\b.*")) ||
            lower.count { it.isDigit() } > lower.length / 2
    }

    private fun sanitizeNamePart(value: String): String? {
        return value
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim('_', '.', '-', ' ')
            .takeIf { it.length >= 2 }
    }

    private fun normalizeForMatching(value: String): String =
        normalizeAscii(value).lowercase(Locale.US)

    private fun normalizeAscii(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    private fun normalizeDate(year: String, month: String, day: String): String? {
        val monthNumber = month.toIntOrNull() ?: return null
        val dayNumber = day.toIntOrNull() ?: return null
        if (monthNumber !in 1..12 || dayNumber !in 1..31) return null
        return "%s-%02d-%02d".format(Locale.US, year, monthNumber, dayNumber)
    }
}
