package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivity
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore

/**
 * Extracted metadata from a document.
 */
data class DocumentEntities(
    val issuer: String? = null,
    /**
     * The issuer's own confidence. Null means unscored, and an unscored issuer
     * is never rendered in a name; the value itself still serves folder learning.
     */
    val issuerConfidence: SemanticConfidenceScore? = null,
    val documentTitle: String? = null,
    /**
     * The ranking confidence of [documentTitle]. Null means unscored, and an
     * unscored title is never rendered: returning text alone earns no trust.
     */
    val documentTitleConfidence: SemanticConfidenceScore? = null,
    /**
     * The controlled short name of [documentTitle] (pre-save S4.3), set only with it. The name
     * shows it in place of the printed title; privacy and confidence still judge [documentTitle].
     */
    val documentTitleShortForm: String? = null,
    /**
     * An issuer found for a document without type evidence (pre-save slice S2), kept apart from
     * [issuer] so it never feeds the type confidence, folders, learning or the stored issuer. Only
     * the name policy reads it, and only when its own anchor confirms the issuer role.
     */
    val standaloneIssuer: String? = null,
    val standaloneIssuerConfidence: SemanticConfidenceScore? = null,
    val date: String? = null,      // ISO format: yyyy-MM-dd
    val amount: String? = null,    // Formatted string (e.g. "245.20 EUR")
    val documentNumber: String? = null,
    val language: String? = null,
    val matchedKeywords: List<String> = emptyList(),
    /** Sensitivity found in the text itself; the naming policy combines it with the type. */
    val contentSensitivity: NamingSensitivity = NamingSensitivity.NONE
)
