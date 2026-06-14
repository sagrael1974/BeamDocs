package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Shared Smart Recognition confidence thresholds.
 *
 * Keep UI labels, naming/folder behavior and future model fusion calibrated to
 * the same visible / detected contract.
 */
object RecognitionThresholds {
    const val MIN_VISIBLE_CONFIDENCE = 0.4f
    const val MIN_DETECTED_CONFIDENCE = 0.7f

    fun isVisible(confidence: Float?): Boolean =
        (confidence ?: 0f) >= MIN_VISIBLE_CONFIDENCE

    fun isDetected(confidence: Float?): Boolean =
        (confidence ?: 0f) >= MIN_DETECTED_CONFIDENCE
}
