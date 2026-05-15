package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class DocumentNameGenerator @Inject constructor() {

    fun generate(
        type: DocumentType,
        entities: DocumentEntities,
        confidence: ConfidenceBreakdown,
        createdAtMillis: Long
    ): String {
        val date = entities.date ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(createdAtMillis))
        val issuer = entities.issuer?.let { sanitizeIssuer(it) }
        val typeName = getEnglishTypeName(type)
        val documentTitle = entities.documentTitle?.let { sanitize(it) }
        val number = entities.documentNumber?.let { sanitize(it) }
        val amount = entities.amount?.let { sanitize(it) }

        val name = when {
            confidence.overall >= 0.7f -> {
                // High confidence: Detailed name
                val parts = when (type) {
                    DocumentType.RECEIPT -> listOfNotNull(issuer, typeName, date, amount)
                    DocumentType.HOUSING_FEES -> listOfNotNull(issuer, typeName, date)
                    DocumentType.MEDICAL -> listOfNotNull(issuer, typeName, date)
                    DocumentType.BANK -> listOfNotNull(issuer, documentTitle ?: typeName, date)
                    else -> listOfNotNull(issuer, typeName, date, number)
                }
                parts.joinToString(" ")
            }
            confidence.overall >= 0.4f -> {
                // Medium confidence: Basic name
                listOfNotNull(issuer, "Document", date).joinToString(" ")
            }
            else -> {
                // Low confidence: Fallback
                "Document $date"
            }
        }

        return normalizeName(name).take(72).trim()
    }

    private fun getEnglishTypeName(type: DocumentType): String = when (type) {
        DocumentType.INVOICE -> "Invoice"
        DocumentType.RECEIPT -> "Receipt"
        DocumentType.CONTRACT -> "Contract"
        DocumentType.TAX -> "Tax"
        DocumentType.INSURANCE -> "Insurance"
        DocumentType.OFFICIAL_LETTER -> "Letter"
        DocumentType.MEDICAL -> "Medical"
        DocumentType.BANK -> "Bank"
        DocumentType.CAR -> "Car"
        DocumentType.WORK -> "Work"
        DocumentType.HOUSING_FEES -> "Housing Fees"
        DocumentType.NOTE -> "Note"
        DocumentType.OTHER -> "Document"
    }

    private fun sanitize(value: String): String {
        return value
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)\\s+s\\s*p\\s*\\.?\\s*(?:z\\s*\\.?\\s*[o0]\\s*\\.?\\s*[o0]\\s*\\.?)?\\s*\\.?$"), "")
            .trim()
    }

    private fun sanitizeIssuer(value: String): String {
        val sanitized = sanitize(value)
        return when {
            sanitized.contains("BNP PARIBAS", ignoreCase = true) -> "BNP PARIBAS"
            else -> sanitized
        }
    }

    private fun normalizeName(value: String): String {
        return value
            .replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)(\\p{L})(20\\d{2}[-/.]\\d{1,2}[-/.]\\d{1,2})"), "$1 $2")
            .replace(Regex("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b")) {
                "%s-%02d-%02d".format(
                    Locale.US,
                    it.groupValues[1],
                    it.groupValues[2].toInt(),
                    it.groupValues[3].toInt()
                )
            }
            .trim()
    }
}
