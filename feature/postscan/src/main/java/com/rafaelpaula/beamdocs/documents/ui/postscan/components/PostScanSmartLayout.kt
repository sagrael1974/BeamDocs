package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Share of the available content height the PDF preview may claim before it is
 * clamped. Kept below the old 0.70 so that at large font scale the form and the
 * Save bar keep room instead of being pushed off screen.
 */
internal const val POST_SCAN_PREVIEW_HEIGHT_FRACTION = 0.62f

/**
 * Preview height derived from the height actually left for scrolling content —
 * i.e. after the top bar and the sticky bottom Save bar have taken their share.
 *
 * The preview takes [POST_SCAN_PREVIEW_HEIGHT_FRACTION] of that space, is capped
 * at [preferredPreviewHeight] so it never dominates a tall screen, and is floored
 * at [minimumPreviewHeight] so the existing minimum survives regardless of the
 * Smart strip. Content scrolls rather than the preview eating the Save bar.
 */
internal fun postScanPreviewHeight(
    availableContentHeight: Dp,
    preferredPreviewHeight: Dp,
    minimumPreviewHeight: Dp
): Dp {
    if (availableContentHeight <= 0.dp) return minimumPreviewHeight
    val share = availableContentHeight * POST_SCAN_PREVIEW_HEIGHT_FRACTION
    return minOf(share, preferredPreviewHeight).coerceAtLeast(minimumPreviewHeight)
}

/**
 * Approximate height of the sticky bottom Save bar, subtracted from the full
 * height before computing the preview. At very large font scale the Save and
 * Discard buttons stack, so the bar is taller.
 */
internal fun postScanBottomBarHeight(policy: BeamUi.AdaptivePolicy): Dp {
    val actionsHeight = if (policy.useStackedActionCta) {
        BeamUi.minTouchTarget * 2f + BeamUi.space8
    } else {
        BeamUi.minTouchTarget
    }
    val verticalPadding = BeamUi.space8 * 2f + policy.bottomBarContentPadding
    return actionsHeight + verticalPadding
}
