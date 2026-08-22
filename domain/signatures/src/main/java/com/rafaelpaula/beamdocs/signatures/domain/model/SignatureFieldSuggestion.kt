package com.rafaelpaula.beamdocs.signatures.domain.model

/**
 * A likely signature-field location found by OCR. Coordinates are normalized
 * (0..1); [pageIndex] is the page the field was found on, set by the caller that
 * knows which page it scanned.
 */
data class SignatureFieldSuggestion(
    val xPercent: Float,
    val yPercent: Float,
    val widthPercent: Float,
    val pageIndex: Int = 0
)
