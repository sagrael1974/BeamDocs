package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentCandidate
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentCandidateSet
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguage
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentTypeEvidencePolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.EvidenceItem
import com.rafaelpaula.beamdocs.documents.domain.intelligence.EvidencePenalty
import com.rafaelpaula.beamdocs.documents.domain.intelligence.EvidenceType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegment
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import javax.inject.Inject

class DocumentCandidateExtractor @Inject constructor(
    private val typeClassifier: DocumentTypeClassifier,
    private val entityExtractor: DocumentEntityExtractor
) {

    fun extract(
        text: OcrDocumentText,
        detectedEntities: List<OcrTextEntitySpan> = emptyList(),
        detectedLanguage: DetectedLanguage? = null
    ): DocumentCandidateSet {
        val classification = typeClassifier.classify(text)
        val positiveEvidenceByType = classification.evidence
            .filter { it.documentType != null && it.weight > 0f }
            .groupBy { requireNotNull(it.documentType) }
        val entityEvidenceByType = detectedEntities
            .toEntityCandidateEvidence()
            .groupBy { requireNotNull(it.documentType) }
        val structureEvidenceByType = text.structuralSegments
            .toStructureCandidateEvidence()
            .groupBy { requireNotNull(it.documentType) }

        val candidateTypes = (positiveEvidenceByType.keys + classification.type)
            .distinct()

        val rawCandidates = candidateTypes.map { type ->
            val evidence = positiveEvidenceByType[type].orEmpty() +
                entityEvidenceByType[type].orEmpty() +
                structureEvidenceByType[type].orEmpty()
            val score = evidence.sumOf { it.weight.toDouble() }.toFloat()
            val selected = type == classification.type

            DocumentCandidate(
                type = type,
                score = if (selected) classification.score else score,
                confidence = if (selected) classification.confidence else alternateConfidence(score, classification.score),
                entities = if (type == DocumentType.OTHER && evidence.isEmpty()) {
                    entityExtractor.extractStandaloneName(text)
                } else {
                    entityExtractor.extract(text, type, detectedLanguage)
                },
                evidence = evidence,
                penalties = detectPenalties(type, text, evidence),
                isSelected = selected
            )
        }

        val candidates = rawCandidates.sortedWith(
            compareByDescending<DocumentCandidate> { it.isSelected }
                .thenByDescending { it.score }
                .thenBy { it.type.name }
        )
        val selected = candidates.first { it.isSelected }

        return DocumentCandidateSet(
            selected = selected,
            candidates = candidates,
            classification = classification,
            detectedEntities = detectedEntities,
            structuralSegments = text.structuralSegments
        )
    }

    private fun List<OcrTextEntitySpan>.toEntityCandidateEvidence(): List<EvidenceItem> =
        flatMap { entity ->
            entity.type.supportedDocumentTypes().map { type ->
                EvidenceItem(
                    documentType = type,
                    evidenceType = EvidenceType.ENTITY,
                    text = entity.type.name,
                    weight = ENTITY_EVIDENCE_WEIGHT,
                    reason = "Detected OCR entity: ${entity.type.name}"
                )
            }
        }

    private fun OcrTextEntityType.supportedDocumentTypes(): List<DocumentType> =
        when (this) {
            OcrTextEntityType.IBAN,
            OcrTextEntityType.BANK_ACCOUNT -> listOf(
                DocumentType.BANK,
                DocumentType.INVOICE,
                DocumentType.HOUSING_FEES
            )
            OcrTextEntityType.AMOUNT,
            OcrTextEntityType.REFERENCE -> listOf(
                DocumentType.INVOICE,
                DocumentType.RECEIPT,
                DocumentType.HOUSING_FEES
            )
            OcrTextEntityType.DATE,
            OcrTextEntityType.EMAIL,
            OcrTextEntityType.PHONE,
            OcrTextEntityType.URL -> emptyList()
        }

    private fun List<OcrTextStructuralSegment>.toStructureCandidateEvidence(): List<EvidenceItem> =
        flatMap { segment ->
            segment.type.supportedDocumentTypes().map { type ->
                EvidenceItem(
                    documentType = type,
                    evidenceType = EvidenceType.STRUCTURE,
                    text = segment.type.name,
                    weight = STRUCTURE_EVIDENCE_WEIGHT * segment.confidence.coerceIn(0, 100) / 100f,
                    reason = "Detected OCR structure: ${segment.type.name}"
                )
            }
        }

    private fun OcrTextStructuralSegmentType.supportedDocumentTypes(): List<DocumentType> =
        when (this) {
            OcrTextStructuralSegmentType.PAYMENT,
            OcrTextStructuralSegmentType.TABLE_LIKE -> listOf(
                DocumentType.INVOICE,
                DocumentType.RECEIPT,
                DocumentType.HOUSING_FEES
            )
            OcrTextStructuralSegmentType.HEADER,
            OcrTextStructuralSegmentType.ADDRESS,
            OcrTextStructuralSegmentType.BODY,
            OcrTextStructuralSegmentType.FOOTER -> emptyList()
        }

    private fun alternateConfidence(score: Float, selectedScore: Float): Float {
        if (score <= 0f) return 0.1f
        val denominator = selectedScore.takeIf { it > 0f } ?: score
        return (score / denominator)
            .coerceIn(0.1f, 0.95f)
    }

    private fun detectPenalties(
        type: DocumentType,
        text: OcrDocumentText,
        evidence: List<EvidenceItem>
    ): List<EvidencePenalty> {
        val penalties = mutableListOf<EvidencePenalty>()
        penalties += DocumentTypeEvidencePolicy.strongConflictsFor(type, text, evidence)

        if (type != DocumentType.BANK) return penalties

        if (text.matchingReady.contains("rejestru dluznikow") ||
            text.matchingReady.contains("powiadomienie o wpisaniu")
        ) {
            penalties += EvidencePenalty(
                type = type,
                reason = "Bank-like terms appear inside debt registry notice context",
                weight = -4.0f,
                text = "rejestru dluznikow"
            )
        }

        if (evidence.any { it.text == "bank" } && text.matchingReady.contains("dane wierzyciela")) {
            penalties += EvidencePenalty(
                type = type,
                reason = "Generic bank mention is weaker than creditor section context",
                weight = -2.0f,
                text = "dane wierzyciela"
            )
        }

        return penalties
    }

    private companion object {
        private const val ENTITY_EVIDENCE_WEIGHT = 0.2f
        private const val STRUCTURE_EVIDENCE_WEIGHT = 0.15f
    }
}
