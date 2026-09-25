package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The largest share of the height above the Save actions the PDF preview may
 * claim. The scan is the subject of this screen, so it gets the lion's share
 * whenever the form leaves it the room.
 */
internal const val POST_SCAN_PREVIEW_HEIGHT_FRACTION = 0.70f

/**
 * Ceiling for the PDF preview, from measured heights rather than estimates.
 *
 * [availableHeight] is everything above the Save actions; [formHeight] is the
 * rest of the body — the form with its gaps and padding. The preview takes what
 * the form leaves, clamped between [minimumPreviewHeight] and
 * [POST_SCAN_PREVIEW_HEIGHT_FRACTION] of the available height (never below the
 * minimum). When even the minimum does not fit beside the form, the body
 * scrolls; neither the text nor a touch target shrinks to make it fit.
 *
 * It is a ceiling, not a slot: the tray still hugs the page, so a landscape page
 * does not leave a forced empty band under it.
 */
internal fun postScanPreviewHeightLimit(
    availableHeight: Dp,
    formHeight: Dp,
    minimumPreviewHeight: Dp
): Dp {
    val available = availableHeight.coerceAtLeast(0.dp)
    val maximum = (available * POST_SCAN_PREVIEW_HEIGHT_FRACTION).coerceAtLeast(minimumPreviewHeight)
    return (available - formHeight).coerceIn(minimumPreviewHeight, maximum)
}
