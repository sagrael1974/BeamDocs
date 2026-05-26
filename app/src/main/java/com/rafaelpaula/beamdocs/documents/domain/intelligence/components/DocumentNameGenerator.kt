package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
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
        val number = entities.documentNumber
            ?.let { sanitize(it) }
            ?.takeUnless(::looksLikeTechnicalCode)
        val amount = entities.amount?.let { sanitize(it) }

        val name = when {
            RecognitionThresholds.isDetected(confidence.overall) ->
                DocumentNamingPolicy.highConfidenceParts(type, issuer, typeName, documentTitle, date, number, amount)
                    .joinToString(" ")
            RecognitionThresholds.isVisible(confidence.overall) ->
                DocumentNamingPolicy.mediumConfidenceParts(type, issuer, typeName, documentTitle, date)
                    .joinToString(" ")
            else ->
                DocumentNamingPolicy.lowConfidenceParts(documentTitle, date)
                    .joinToString(" ")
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
            sanitized.contains(Regex("(?i)\\bING[-\\s]?(?:DiBa|DiBo|DiRo)?\\b")) -> "ING"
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

    private fun looksLikeTechnicalCode(value: String): Boolean {
        val compact = value.replace(Regex("[^A-Za-z0-9]"), "")
        return compact.length >= 8 &&
            compact.any { it.isLetter() } &&
            compact.any { it.isDigit() } &&
            compact.count { it.isDigit() } >= 3
    }
}
