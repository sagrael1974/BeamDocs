package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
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
        
        val overall = (
            typeScore * 0.4f +
            issuerScore * 0.4f +
            dateScore * 0.2f
        ).coerceIn(0.0f, 1.0f)
        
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
