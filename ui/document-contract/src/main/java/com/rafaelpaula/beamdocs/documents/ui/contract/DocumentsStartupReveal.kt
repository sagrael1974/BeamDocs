package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.core.ui.callback.noOp1

/** How far a documents surface has come towards the screen the start may reveal. */
enum class DocumentsReadiness {
    NONE,

    /** A result from the database, not `Loading`, is laid out. */
    DATA_PLACED,

    /** [DATA_PLACED], and the first screen shows its final thumbnails. */
    SETTLED
}

/**
 * The start-up splash, as a documents surface sees it. While [pending] the app holds the splash
 * until this surface reports itself ready through [onReadiness], so the surface enters at rest -
 * no fade between loading and result - and leaves its background work until after the reveal.
 * Everywhere else, tests included, there is no splash and [None] applies.
 */
data class DocumentsStartupReveal(
    val pending: Boolean,
    val onReadiness: (DocumentsReadiness) -> Unit
) {
    companion object {
        val None = DocumentsStartupReveal(pending = false, onReadiness = noOp1())
    }
}
