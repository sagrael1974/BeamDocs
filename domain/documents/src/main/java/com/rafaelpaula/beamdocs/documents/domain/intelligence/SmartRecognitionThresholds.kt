package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Final Smart Recognition resolver thresholds.
 *
 * Scores and margins are expressed on a 0..100 scale so rule, model and
 * correction-memory signals can later be compared without leaking raw evidence.
 */
object SmartRecognitionThresholds {
    const val HIGH_SCORE = 75f
    const val MEDIUM_SCORE = 55f
    const val HIGH_MARGIN = 15f

    const val STRONG_CONFLICT_WEIGHT = 2f
}
