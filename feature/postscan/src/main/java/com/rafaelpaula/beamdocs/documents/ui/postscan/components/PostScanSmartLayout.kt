package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Share of the available content height the PDF preview claims. The scan is the
 * subject of this screen, so it gets the lion's share; the tool rail and the
 * Smart strip fill what is left and scroll if they do not fit.
 */
internal const val POST_SCAN_PREVIEW_HEIGHT_FRACTION = 0.70f

/**
 * Preview height derived from the height actually left for scrolling content —
 * i.e. after the top bar and the sticky bottom Save bar have taken their share.
 *
 * The preview takes [POST_SCAN_PREVIEW_HEIGHT_FRACTION] of that space and is
 * floored at [minimumPreviewHeight]. There is deliberately no upper cap: a fixed
 * one left a tall screen with dead space below the tool rail. The share is
 * proportional, so a large font scale shrinks the preview along with everything
 * else and content scrolls rather than the preview eating the Save bar.
 */
internal fun postScanPreviewHeight(
    availableContentHeight: Dp,
    minimumPreviewHeight: Dp
): Dp {
    if (availableContentHeight <= 0.dp) return minimumPreviewHeight
    val share = availableContentHeight * POST_SCAN_PREVIEW_HEIGHT_FRACTION
    return share.coerceAtLeast(minimumPreviewHeight)
}

/**
 * Approximate height the Save bar occupies at the bottom of the screen. It is
 * subtracted from the full height before computing the preview, and it is also
 * the bottom padding the scrolling content reserves — the bar floats over that
 * content, so anything under it would otherwise be unreachable.
 *
 * At very large font scale the Save and Discard buttons stack, so the bar is
 * taller. The pill's own padding and the margins that keep it off the screen
 * edges are part of the height: leaving them out overestimates the room left for
 * the preview.
 */
internal fun postScanBottomBarHeight(policy: BeamUi.AdaptivePolicy): Dp {
    val actionsHeight = if (policy.useStackedActionCta) {
        BeamUi.minTouchTarget * 2f + BeamUi.space8
    } else {
        BeamUi.minTouchTarget
    }
    val pillPadding = BeamUi.space8 * 2f
    val outerMargin = BeamUi.space8 + BeamUi.space12 + policy.bottomBarContentPadding
    return actionsHeight + pillPadding + outerMargin
}
