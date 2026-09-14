package com.rafaelpaula.beamdocs.documents.ui.viewer

import com.rafaelpaula.beamdocs.documents.ui.contract.OcrPanelPosition

private const val OcrPanelHalfHeightFraction = 0.56f

internal data class OcrPanelAnchorLayout(
    val expandedOffsetPx: Float,
    val halfOffsetPx: Float,
    val collapsedOffsetPx: Float
)

/**
 * How far the sheet has travelled from its collapsed anchor, as 0..1. A
 * collapsed anchor at zero means there is no travel left to measure and the
 * panel is fully expanded.
 */
internal fun ocrPanelExpansionProgress(
    collapsedOffsetPx: Float,
    renderedOffsetPx: Float
): Float = if (collapsedOffsetPx > 0f) {
    ((collapsedOffsetPx - renderedOffsetPx) / collapsedOffsetPx).coerceIn(0f, 1f)
} else {
    1f
}

internal fun calculateOcrPanelAnchors(
    workspaceHeightPx: Float,
    navigationInsetPx: Float,
    collapsedHeightPx: Float,
    collapsedBottomInsetPx: Float = 0f,
    headerHeightPx: Float,
    minVisiblePdfHeightPx: Float,
    minHalfHeightPx: Float
): OcrPanelAnchorLayout {
    val safeWorkspaceHeight = workspaceHeightPx.coerceAtLeast(1f)
    val safeNavigationInset = navigationInsetPx.coerceAtLeast(0f)
    val safeCollapsedHeight = collapsedHeightPx
        .coerceAtLeast(headerHeightPx)
        .coerceAtLeast(1f)
    val safeCollapsedBottomInset = collapsedBottomInsetPx.coerceAtLeast(0f)
    val collapsedVisibleHeight = (safeCollapsedHeight + safeNavigationInset)
        .coerceAtMost(safeWorkspaceHeight)
    val collapsedOffset = (safeWorkspaceHeight - collapsedVisibleHeight - safeCollapsedBottomInset)
        .coerceAtLeast(0f)
    val maxHalfVisibleHeight = (safeWorkspaceHeight - minVisiblePdfHeightPx.coerceAtLeast(0f))
        .coerceAtLeast(collapsedVisibleHeight + 1f)
    val preferredHalfVisibleHeight = (safeWorkspaceHeight * OcrPanelHalfHeightFraction)
        .coerceAtLeast(minHalfHeightPx)
        .coerceIn(collapsedVisibleHeight + 1f, maxHalfVisibleHeight)
    val halfOffset = (safeWorkspaceHeight - preferredHalfVisibleHeight)
        .coerceIn(0f, collapsedOffset)

    return OcrPanelAnchorLayout(
        expandedOffsetPx = 0f,
        halfOffsetPx = halfOffset,
        collapsedOffsetPx = collapsedOffset
    )
}

internal fun isOcrPanelDragEnabled(
    position: OcrPanelPosition,
    currentValue: OcrPanelPosition,
    targetValue: OcrPanelPosition,
    isPredictiveBackInProgress: Boolean
): Boolean =
    !isPredictiveBackInProgress &&
        (
            position != OcrPanelPosition.Collapsed ||
                currentValue != OcrPanelPosition.Collapsed ||
                targetValue != OcrPanelPosition.Collapsed
            )

/**
 * The moving OCR sheet stays mounted while the panel is open or still in any
 * transition toward Collapsed (drag, fling settle, or predictive back). Only
 * once every signal has settled at Collapsed does the sheet unmount.
 */
internal fun isOcrSheetMounted(
    position: OcrPanelPosition,
    currentValue: OcrPanelPosition,
    targetValue: OcrPanelPosition,
    isPredictiveBackInProgress: Boolean
): Boolean =
    isPredictiveBackInProgress ||
        position != OcrPanelPosition.Collapsed ||
        currentValue != OcrPanelPosition.Collapsed ||
        targetValue != OcrPanelPosition.Collapsed

/**
 * The collapsed OCR dock in the Detail layout owns the OCR hit target only once
 * the sheet has fully settled at Collapsed. It is the exact complement of
 * [isOcrSheetMounted], so the sheet and the dock are never interactive at the
 * same time — there are never two active OCR hit targets mid-transition.
 */
internal fun isCollapsedOcrDockInteractive(
    position: OcrPanelPosition,
    currentValue: OcrPanelPosition,
    targetValue: OcrPanelPosition,
    isPredictiveBackInProgress: Boolean
): Boolean =
    !isOcrSheetMounted(
        position = position,
        currentValue = currentValue,
        targetValue = targetValue,
        isPredictiveBackInProgress = isPredictiveBackInProgress
    )
