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
        val issuer = entities.issuer?.let { sanitize(it) }
        val typeName = getEnglishTypeName(type)
        val number = entities.documentNumber?.let { sanitize(it) }
        val amount = entities.amount?.let { sanitize(it) }

        val name = when {
            confidence.overall >= 0.7f -> {
                // High confidence: Detailed name
                val parts = when (type) {
                    DocumentType.RECEIPT -> listOfNotNull(issuer, typeName, date, amount)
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

        return name.take(72).trim()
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
        DocumentType.NOTE -> "Note"
        DocumentType.OTHER -> "Document"
    }

    private fun sanitize(value: String): String {
        return value
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
