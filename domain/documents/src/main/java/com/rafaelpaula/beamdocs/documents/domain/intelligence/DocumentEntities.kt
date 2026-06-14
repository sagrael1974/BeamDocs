package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Extracted metadata from a document.
 */
data class DocumentEntities(
    val issuer: String? = null,
    val documentTitle: String? = null,
    val date: String? = null,      // ISO format: yyyy-MM-dd
    val amount: String? = null,    // Formatted string (e.g. "245.20 EUR")
    val documentNumber: String? = null,
    val language: String? = null,
    val matchedKeywords: List<String> = emptyList()
)
