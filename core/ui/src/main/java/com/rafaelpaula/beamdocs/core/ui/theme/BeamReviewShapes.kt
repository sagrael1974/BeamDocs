package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The cards of the post-scan review (name field, folder card, Smart card; `postscan-b-screen`): radius
 * 24 under Redesign B (`input-field`), [BeamRadius.lg] under Quiet Professional. The design is picked
 * here from the theme the screen provides, never at a call site, so no feature file names a
 * Redesign B token.
 */
object BeamReviewShapes {
    val cardRadius: Dp
        @Composable
        @ReadOnlyComposable
        get() = currentReviewCardRadius()

    val card: Shape
        @Composable
        @ReadOnlyComposable
        get() = RoundedCornerShape(currentReviewCardRadius())
}

/** Sizes of the post-scan review's header, name field and folder card (`docs/design.md` -> PostScan). */
object BeamReviewMetrics {
    /** The name field's outline at rest. */
    val fieldBorderRest: Dp = 2.dp

    /** The name field's outline while focused: wider than at rest, so focus is not colour alone. */
    val fieldBorderFocused: Dp = 3.dp

    /** The outer focus ring around the focused name field, in `focused-border` at [FOCUS_RING_ALPHA]. */
    val fieldFocusRing: Dp = 2.dp

    const val FOCUS_RING_ALPHA: Float = 0.4f

    /** The folder card's squircle and the glyph inside it. */
    val folderSquircle: Dp = 44.dp
    val folderGlyph: Dp = 22.dp

    /** The folder card's chevron. */
    val chevron: Dp = 18.dp
}
