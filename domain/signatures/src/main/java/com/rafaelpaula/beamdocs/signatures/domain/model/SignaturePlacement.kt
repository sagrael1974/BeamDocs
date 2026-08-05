package com.rafaelpaula.beamdocs.signatures.domain.model

import java.io.Serializable

/**
 * Normalized (0..1) signature position on a specific page. [Serializable] so the
 * ViewModel can persist the per-page placement map through process death via
 * SavedStateHandle — the fields are just numbers.
 */
data class SignaturePlacement(
    val pageIndex: Int = 0,
    val xPercent: Float,
    val yPercent: Float,
    val widthPercent: Float,
    /**
     * True once this placement was put where it is deliberately — dragged/resized by
     * the user, or taken from a detected signature field. Height-aware default sizing
     * only ever rewrites placements where this is `false`, so it can never resize
     * something a user dragged to the spot the default happens to occupy.
     */
    val isUserPositioned: Boolean = false
) : Serializable {
    private companion object {
        // The UID the compiler derived for the four-field version of this class. Pinned
        // here so a placement serialized into SavedStateHandle by an older build still
        // deserializes; [isUserPositioned] then comes back as the Java default, false.
        private const val serialVersionUID: Long = -8723685326469518563L
    }
}
