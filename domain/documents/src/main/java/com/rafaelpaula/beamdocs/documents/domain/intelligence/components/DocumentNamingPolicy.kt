package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import java.text.Normalizer
import java.util.Locale

/**
 * Product rules for suggested document names.
 *
 * Dates are useful disambiguators for repeatable financial documents, but they
 * add noise to official forms whose date is already shown in document metadata.
 */
internal object DocumentNamingPolicy {

    fun highConfidenceParts(
        type: DocumentType,
        issuer: String?,
        typeName: String,
        documentTitle: String?,
        date: String
    ): List<String> {
        val distinctTypeName = typeName.takeUnless { issuer.containsWholeWord(it) }
        return when (type) {
            DocumentType.RECEIPT -> listOfNotNull(issuer, distinctTypeName, date)
            DocumentType.HOUSING_FEES -> listOfNotNull(issuer, distinctTypeName, date)
            DocumentType.MEDICAL -> listOfNotNull(issuer, distinctTypeName, date)
            DocumentType.BANK -> listOfNotNull(issuer, documentTitle ?: distinctTypeName, date)
            DocumentType.TAX -> listOfNotNull(issuer, documentTitle ?: distinctTypeName, date)
            DocumentType.OFFICIAL_LETTER -> listOfNotNull(issuer, documentTitle ?: distinctTypeName)
            else -> listOfNotNull(issuer, distinctTypeName, date)
        }
    }

    fun mediumConfidenceParts(
        type: DocumentType,
        issuer: String?,
        typeName: String,
        documentTitle: String?,
        date: String
    ): List<String> {
        val label = documentTitle ?: typeName.takeUnless {
            type == DocumentType.OTHER || issuer.containsWholeWord(it)
        }
        return when {
            type == DocumentType.OFFICIAL_LETTER && label != null -> listOfNotNull(issuer, label)
            label == null && issuer == null -> listOf("Scan", date)
            else -> listOfNotNull(issuer, label, date)
        }
    }

    fun lowConfidenceParts(documentTitle: String?, date: String): List<String> =
        listOfNotNull(documentTitle ?: "Scan", date)

    private fun String?.containsWholeWord(value: String): Boolean {
        if (this.isNullOrBlank() || value.isBlank()) return false

        val foldedIssuer = asciiFold(this)
        val foldedValue = asciiFold(value)
        return Regex("(^|[^A-Z0-9])${Regex.escape(foldedValue)}(?=$|[^A-Z0-9])")
            .containsMatchIn(foldedIssuer)
    }

    private fun asciiFold(value: String): String =
        Normalizer.normalize(value.replace("ł", "l").replace("Ł", "L"), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .uppercase(Locale.ROOT)
}
