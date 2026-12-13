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

/** Sizes of the post-scan review's header, name field, folder card and action bar (`docs/design.md` -> PostScan). */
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

    /** The action bar's band padding above and below the actions (B5); the sides follow the screen padding. */
    val barPaddingTop: Dp = 14.dp
    val barPaddingBottom: Dp = 20.dp

    /** Save and Discard: pills at least this high (board row 10, 11). */
    val actionMinHeight: Dp = 60.dp

    /** The start and end padding inside each action pill, around its icon and label. */
    val actionHorizontalPadding: Dp = 22.dp

    /** The space between an action's icon and its label. */
    val actionIconGap: Dp = 8.dp

    /**
     * Low window (B7, `postscan-b-lowwindow`): the room the form pane must keep for the form, after
     * the header and its measured action bar, before the review splits into two panes.
     */
    val lowWindowFormMinHeight: Dp = 96.dp

    /** Low window: the preview pane's narrowest width; it otherwise takes [LOW_WINDOW_PREVIEW_FRACTION]. */
    val lowWindowPreviewMinWidth: Dp = 280.dp

    /** Low window: the preview pane's share of the review's width (board `B-PostScan-Niskie-B`). */
    const val LOW_WINDOW_PREVIEW_FRACTION: Float = 0.46f
}
