package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.layout.isWideCompactHeightWindow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewMetrics

/** How the post-scan review lays out its preview, form and actions (B7, `postscan-b-lowwindow`). */
internal enum class PostScanReviewLayoutMode {
    /** The preview above the form, the actions below both; everything above the actions scrolls. */
    SingleColumn,

    /** The preview pane beside the form pane, the actions at the bottom of the form pane. */
    TwoPane
}

/**
 * B7: two panes when the window - the configuration's screen size, as Detail's dock and the shell's
 * rail read it (on API 35+ it includes the system bars), the keyboard ignored - is wide but of
 * compact height - the same rule ([isWideCompactHeightWindow]) that moves Detail's dock and the
 * shell's tabs to the side - and the form pane, after the header ([bodyHeight] is what is left under
 * it) and the action bar measured at the form pane's width ([actionBarHeight]), keeps at least
 * [BeamReviewMetrics.lowWindowFormMinHeight] for the form. Otherwise the single column, as before.
 *
 * [heldMode] is the mode chosen for this window before the keyboard rose: while the keyboard is up
 * the mode never changes.
 */
internal fun postScanReviewLayoutModeFor(
    windowWidth: Dp,
    windowHeight: Dp,
    bodyHeight: Dp,
    actionBarHeight: Dp,
    heldMode: PostScanReviewLayoutMode? = null
): PostScanReviewLayoutMode {
    if (heldMode != null) return heldMode
    if (!isWideCompactHeightWindow(width = windowWidth, height = windowHeight)) {
        return PostScanReviewLayoutMode.SingleColumn
    }
    val formRoom = bodyHeight - actionBarHeight
    return if (formRoom >= BeamReviewMetrics.lowWindowFormMinHeight) {
        PostScanReviewLayoutMode.TwoPane
    } else {
        PostScanReviewLayoutMode.SingleColumn
    }
}

/** The preview pane's width in a two-pane review [reviewWidth] wide: 46 %, at least 280 dp. */
internal fun postScanTwoPanePreviewWidth(reviewWidth: Dp): Dp =
    maxOf(reviewWidth * BeamReviewMetrics.LOW_WINDOW_PREVIEW_FRACTION, BeamReviewMetrics.lowWindowPreviewMinWidth)
