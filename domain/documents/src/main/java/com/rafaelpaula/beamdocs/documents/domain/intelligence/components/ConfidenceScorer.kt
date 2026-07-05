package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentCandidateSet
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import javax.inject.Inject

class ConfidenceScorer @Inject constructor() {

    fun score(
        typeResult: DocumentTypeClassifier.ClassificationResult,
        entities: DocumentEntities,
        candidateSet: DocumentCandidateSet? = null
    ): ConfidenceBreakdown {
        val typeScore = typeResult.confidence
        val issuerScore = if (entities.issuer != null) 0.8f else 0.0f
        val dateScore = if (entities.date != null) 0.9f else 0.0f
        val numberScore = if (entities.documentNumber != null) 0.7f else 0.0f
        val amountScore = if (entities.amount != null) 0.6f else 0.0f

        val rawOverall = (
            typeScore * 0.5f +
                issuerScore * 0.25f +
                dateScore * 0.15f +
                numberScore * 0.05f +
                amountScore * 0.05f
            ).coerceIn(0.0f, 1.0f)
        val maxOverallFromType = when {
            typeResult.type == DocumentType.OTHER -> 0.25f
            typeScore < RecognitionThresholds.MIN_VISIBLE_CONFIDENCE -> 0.55f
            typeScore < RecognitionThresholds.MIN_DETECTED_CONFIDENCE -> 0.69f
            else -> 1.0f
        }
        val structureBoost = candidateSet?.selectedStructureBoost(typeResult) ?: 0f
        val confidenceFloor = when {
            typeResult.hasFiscalReceiptContext() -> FISCAL_RECEIPT_CONFIDENCE_FLOOR
            else -> 0f
        }
        val overall = maxOf(rawOverall + structureBoost, confidenceFloor).coerceAtMost(maxOverallFromType)
        
        return ConfidenceBreakdown(
            overall = overall,
            type = typeScore,
            issuer = issuerScore,
            date = dateScore,
            number = numberScore,
            amount = amountScore
        )
    }

}

private fun DocumentTypeClassifier.ClassificationResult.hasFiscalReceiptContext(): Boolean =
    type == DocumentType.RECEIPT &&
        evidence.any { it.text == ReceiptQualityGuards.FISCAL_RECEIPT_CONTEXT_EVIDENCE }

private fun DocumentCandidateSet.selectedStructureBoost(
    typeResult: DocumentTypeClassifier.ClassificationResult
): Float {
    if (typeResult.confidence < RecognitionThresholds.MIN_DETECTED_CONFIDENCE) return 0f
    if (typeResult.type == DocumentType.OTHER) return 0f

    val structuralTypes = structuralSegments.map { it.type }.toSet()
    val hasSupportingStructure = when (selected.type) {
        DocumentType.INVOICE,
        DocumentType.RECEIPT,
        DocumentType.HOUSING_FEES -> structuralTypes.any {
            it == OcrTextStructuralSegmentType.PAYMENT ||
                it == OcrTextStructuralSegmentType.TABLE_LIKE
        }
        else -> false
    }
    return if (hasSupportingStructure) STRUCTURE_CONFIDENCE_BOOST else 0f
}

private const val STRUCTURE_CONFIDENCE_BOOST = 0.03f
private const val FISCAL_RECEIPT_CONFIDENCE_FLOOR = RecognitionThresholds.MIN_DETECTED_CONFIDENCE + 0.02f
