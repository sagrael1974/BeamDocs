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
        const val KEY_MEDICAL = "medical"
        const val KEY_BANK = "bank"
        const val KEY_INSURANCE = "insurance"
        const val KEY_OFFICIAL_LETTER = "official_letter"
        const val KEY_CAR = "car"
        const val KEY_WORK = "work"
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
        private val KEYWORDS_MEDICAL = listOf(
            "karta wizyty", "pacjent", "lekarz", "wywiad", "badanie",
            "rozpoznanie", "zalecenia", "przychodnia", "poradnia",
            "klinika", "medical", "arzt", "patient"
        )
        private val KEYWORDS_BANK = listOf(
            "bank", "bnp paribas", "dyspozycja wkladow", "wypadek smierci",
            "rachunku bankowego", "posiadacz rachunku", "bankowa", "iban"
        )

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
            KEYWORDS_MEDICAL.any { normalizedText.contains(it) } -> KEY_MEDICAL
            KEYWORDS_BANK.any { normalizedText.contains(it) } -> KEY_BANK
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
        // English category prefix – localization of labels happens in the UI layer, not here.
        val categoryPrefix = englishCategoryPrefix(categoryKey)
        val parts = listOfNotNull(
            categoryPrefix,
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

    /**
     * Returns a stable English prefix for a category key.
     * Localized display of categories is handled by [com.rafaelpaula.beamdocs.documents.ui.mapper.CategoryLabelMapper]
     * in the UI layer.
     */
    private fun englishCategoryPrefix(categoryKey: String): String = when (categoryKey) {
        KEY_INVOICE  -> "Invoice"
        KEY_CONTRACT -> "Contract"
        KEY_RECEIPT  -> "Receipt"
        KEY_TAX      -> "Tax"
        KEY_NOTE     -> "Note"
        KEY_MEDICAL  -> "Medical"
        KEY_BANK     -> "Bank"
        KEY_INSURANCE -> "Insurance"
        KEY_OFFICIAL_LETTER -> "Official Letter"
        KEY_CAR -> "Car"
        KEY_WORK -> "Work"
        else         -> "Document"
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
