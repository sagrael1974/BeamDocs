package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Represents a single piece of evidence found during classification.
 */
data class EvidenceItem(
    val documentType: DocumentType?,
    val evidenceType: EvidenceType,
    val text: String,
    val weight: Float,
    val reason: String
)
