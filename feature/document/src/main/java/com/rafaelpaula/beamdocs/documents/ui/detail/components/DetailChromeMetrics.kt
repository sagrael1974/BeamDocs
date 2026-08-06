package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

internal val DetailBottomRailMaxWidth = 520.dp
internal val DetailCollapsedOcrDockSlotHeight = 56.dp

/**
 * The in-place signing editor must reserve the same bottom viewport contract as
 * Detail: OCR dock, the gap before the rail, and the full-width action rail.
 * Keeping this value here makes the cross-feature contract explicit without
 * making signatures depend on document UI implementation details.
 */
internal fun detailSigningBottomChromeHeight(fontScale: Float): Dp =
    DetailCollapsedOcrDockSlotHeight +
        BeamUi.space12 +
        detailBottomRailShellHeight(fontScale) +
        BeamUi.space12

internal fun detailBottomRailShellHeight(fontScale: Float): Dp =
    if (fontScale >= 1.7f) {
        BeamUi.bottomNavLargeTextShellHeight
    } else {
        BeamUi.bottomNavShellHeight
    }

internal fun shouldShowDetailDockLabels(
    availableWidth: Dp,
    labelWidths: List<Dp>,
    fontScale: Float,
    actionGap: Dp = BeamUi.space6,
    minimumActionWidth: Dp = BeamUi.minTouchTarget
): Boolean {
    if (fontScale >= 2f || labelWidths.isEmpty()) return false
    val actionWidth = (availableWidth - actionGap * (labelWidths.size - 1)) / labelWidths.size
    return actionWidth >= minimumActionWidth && labelWidths.all { it <= actionWidth }
}
