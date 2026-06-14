package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Breakdown of confidence scores for different analysis aspects.
 * Values range from 0.0f to 1.0f.
 */
data class ConfidenceBreakdown(
    val overall: Float,
    val type: Float,
    val issuer: Float,
    val date: Float,
    val number: Float,
    val amount: Float
) {
    companion object {
        fun zero() = ConfidenceBreakdown(0f, 0f, 0f, 0f, 0f, 0f)
    }
}
