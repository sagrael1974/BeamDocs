package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType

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
        date: String,
        number: String?,
        amount: String?
    ): List<String> {
        return when (type) {
            DocumentType.RECEIPT -> listOfNotNull(issuer, typeName, date, amount)
            DocumentType.HOUSING_FEES -> listOfNotNull(issuer, typeName, date)
            DocumentType.MEDICAL -> listOfNotNull(issuer, typeName, date)
            DocumentType.BANK -> listOfNotNull(issuer, documentTitle ?: typeName, date)
            DocumentType.TAX -> listOfNotNull(issuer, documentTitle ?: typeName, date, number)
            DocumentType.OFFICIAL_LETTER -> listOfNotNull(issuer, documentTitle ?: typeName)
            else -> listOfNotNull(issuer, typeName, date, number)
        }
    }

    fun mediumConfidenceParts(
        type: DocumentType,
        issuer: String?,
        typeName: String,
        documentTitle: String?,
        date: String
    ): List<String> {
        val label = documentTitle ?: typeName.takeUnless { type == DocumentType.OTHER }
        return when {
            type == DocumentType.OFFICIAL_LETTER && label != null -> listOfNotNull(issuer, label)
            label == null && issuer == null -> listOf("Scan", date)
            else -> listOfNotNull(issuer, label, date)
        }
    }

    fun lowConfidenceParts(documentTitle: String?, date: String): List<String> =
        listOfNotNull(documentTitle ?: "Scan", date)
}
