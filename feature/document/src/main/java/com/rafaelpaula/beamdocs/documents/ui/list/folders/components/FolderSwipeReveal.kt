package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

/**
 * Drag arithmetic behind the folder row's swipe-to-reveal affordance.
 *
 * The numbers used to live inside the gesture callbacks, where nothing could
 * reach them: the open/close decision is what makes a half-finished swipe snap
 * back instead of arming the destructive options surface.
 */

/** Fraction of the reveal width a drag must cross before the row stays open. */
internal const val FolderRevealOpenThresholdFraction = 0.60f

/** Progress above which the revealed options surface accepts a click. */
internal const val FolderRevealActionEnabledProgress = 0.88f

/** Progress above which the row already counts as open for click routing. */
internal const val FolderRevealOpenProgressEpsilon = 0.02f

private const val FolderRevealAlphaStart = 0.10f
private const val FolderRevealAlphaSpan = 0.90f

/** How far the reveal is open, `0f` closed to `1f` fully open. */
internal fun folderRevealProgress(offsetPx: Float, revealWidthPx: Float): Float =
    if (revealWidthPx > 0f) {
        (-offsetPx / revealWidthPx).coerceIn(0f, 1f)
    } else {
        0f
    }

/** Offset after a drag delta, clamped to the closed and fully-open bounds. */
internal fun folderRevealDragOffset(
    currentOffsetPx: Float,
    dragAmountPx: Float,
    revealWidthPx: Float
): Float = (currentOffsetPx + dragAmountPx).coerceIn(-revealWidthPx, 0f)

/** Whether a released drag settles open. */
internal fun shouldOpenFolderReveal(offsetPx: Float, revealWidthPx: Float): Boolean =
    offsetPx <= -revealWidthPx * FolderRevealOpenThresholdFraction

/** Resting offset for a known open state. */
internal fun folderRevealSettledOffset(isOpen: Boolean, revealWidthPx: Float): Float =
    if (isOpen) -revealWidthPx else 0f

/** Content alpha of the revealed surface; it stays invisible while barely open. */
internal fun folderRevealContentAlpha(revealProgress: Float): Float =
    ((revealProgress - FolderRevealAlphaStart) / FolderRevealAlphaSpan).coerceIn(0f, 1f)
