package com.rafaelpaula.beamdocs.documents.domain.classifier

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
        private val KEYWORDS_RECEIPT = listOf("rachunek", "receipt", "paragon", "quittung", "beleg", "total", "suma")
        private val KEYWORDS_TAX = listOf("podat", "tax", "steuer", "urząd skarbowy", "finanzamt", "tax office")
        private val KEYWORDS_NOTE = listOf("notatka", "note", "notiz")
    }

    fun classify(ocrText: String): String {
        val normalizedText = ocrText.lowercase()
        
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
        val date = extractDate(ocrText) ?: "2026-xx-xx"
        val company = extractCompany(ocrText) ?: "Document"
        
        // Format: Category_Company_Date
        val categoryPart = categoryKey.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        val cleanCompany = company.replace(Regex("[^a-zA-Z0-9]"), "_").take(15).trimEnd('_')
        
        return "${categoryPart}_${cleanCompany}_$date"
    }

    private fun extractDate(text: String): String? {
        // Simple regex for YYYY-MM-DD or DD.MM.YYYY
        val regexIso = Regex("\\d{4}-\\d{2}-\\d{2}")
        val regexDot = Regex("\\d{2}\\.\\d{2}\\.\\d{4}")
        
        return regexIso.find(text)?.value ?: regexDot.find(text)?.value
    }

    private fun extractCompany(text: String): String? {
        // Very basic heuristic: first line or first word often contains company
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return null
        
        // Take the first line and try to find a capitalized name
        val firstLine = lines.first()
        val words = firstLine.split(" ").filter { it.length > 2 }
        return words.firstOrNull { it.first().isUpperCase() } ?: words.firstOrNull()
    }
}
