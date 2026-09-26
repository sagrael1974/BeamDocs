package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivity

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
    val matchedKeywords: List<String> = emptyList(),
    /** Sensitivity found in the text itself; the naming policy combines it with the type. */
    val contentSensitivity: NamingSensitivity = NamingSensitivity.NONE
)
