package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier

/**
 * Ranked interpretation option for a scanned document.
 *
 * V1 keeps the selected candidate aligned with the deterministic classifier.
 * Later slices can add an on-device model score without changing the analyzer
 * contract again.
 */
data class DocumentCandidate(
    val type: DocumentType,
    val score: Float,
    val confidence: Float,
    val entities: DocumentEntities,
    val evidence: List<EvidenceItem>,
    val penalties: List<EvidencePenalty> = emptyList(),
    val isSelected: Boolean
)

data class EvidencePenalty(
    val type: DocumentType,
    val reason: String,
    val weight: Float,
    val text: String
)

data class DocumentCandidateSet(
    val selected: DocumentCandidate,
    val candidates: List<DocumentCandidate>,
    val classification: DocumentTypeClassifier.ClassificationResult,
    val detectedEntities: List<OcrTextEntitySpan> = emptyList(),
    val structuralSegments: List<OcrTextStructuralSegment> = emptyList()
)
