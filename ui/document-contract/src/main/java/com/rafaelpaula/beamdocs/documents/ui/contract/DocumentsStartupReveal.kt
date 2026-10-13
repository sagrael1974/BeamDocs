package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Stable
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
 *
 * One instance serves a surface for its whole life, and [pending] is read on demand, not handed
 * down as a value: the reveal then recomposes only what reads it. A value that flipped would
 * invalidate the whole screen in the very frame the splash lifts onto.
 */
@Stable
class DocumentsStartupReveal(
    private val isPending: () -> Boolean,
    val onReadiness: (DocumentsReadiness) -> Unit
) {
    /** A snapshot read: a composition that reads it recomposes when the splash lifts. */
    val pending: Boolean get() = isPending()

    companion object {
        val None = DocumentsStartupReveal(isPending = { false }, onReadiness = noOp1())
    }
}
