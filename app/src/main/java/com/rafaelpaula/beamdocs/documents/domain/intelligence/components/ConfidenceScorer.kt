package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import javax.inject.Inject

class ConfidenceScorer @Inject constructor() {

    fun score(
        typeResult: DocumentTypeClassifier.ClassificationResult,
        entities: DocumentEntities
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
            typeScore < MIN_POSSIBLE_TYPE_SCORE -> 0.55f
            typeScore < MIN_CONFIDENT_TYPE_SCORE -> 0.69f
            else -> 1.0f
        }
        val overall = rawOverall.coerceAtMost(maxOverallFromType)
        
        return ConfidenceBreakdown(
            overall = overall,
            type = typeScore,
            issuer = issuerScore,
            date = dateScore,
            number = numberScore,
            amount = amountScore
        )
    }

    private companion object {
        private const val MIN_POSSIBLE_TYPE_SCORE = 0.4f
        private const val MIN_CONFIDENT_TYPE_SCORE = 0.7f
    }
}
