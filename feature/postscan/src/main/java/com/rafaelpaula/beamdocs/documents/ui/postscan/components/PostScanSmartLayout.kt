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

/** How long the preview takes to hand room to the form, or take it back. */
internal const val POST_SCAN_PREVIEW_RESIZE_MILLIS = 220

/** What the preview does when its ceiling moves. */
internal enum class PostScanPreviewResize { Snap, Animate, Defer }

/**
 * A new window — the first layout, a rotation, a resized split screen — is a
 * new page, so it is laid out at once: nothing on it was where the animation
 * would start. On the same window, the preview never moves under the reader:
 * while [isHeld] the latest ceiling waits, and older ones are not replayed.
 * With animations switched off, the change is immediate.
 */
internal fun postScanPreviewResize(
    isNewWindow: Boolean,
    isHeld: Boolean,
    isReducedMotion: Boolean
): PostScanPreviewResize = when {
    isNewWindow -> PostScanPreviewResize.Snap
    isHeld -> PostScanPreviewResize.Defer
    isReducedMotion -> PostScanPreviewResize.Snap
    else -> PostScanPreviewResize.Animate
}
