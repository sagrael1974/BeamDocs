package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Responsive fallback for the bottom-nav labels
 * (`BeamDocs_UI_System.md`: "Do not clip labels ... use an explicitly approved
 * responsive fallback such as icon-priority labels or controlled wrapping").
 *
 * The shell reserves room for exactly one label line, so controlled wrapping is
 * not available here without changing the bottom-shell height contract that every
 * top-level screen derives its list padding from. The approved fallback that fits
 * the current geometry is icon-priority: when any label cannot fit, the whole bar
 * drops to icons, which then carry the label as their content description.
 *
 * The decision is all-or-nothing on purpose — a bar with three labelled and one
 * unlabelled destination reads as a rendering bug, not as a fallback. This mirrors
 * `shouldShowDetailDockLabels` in the Detail bottom rail.
 */
internal fun shouldShowBottomNavLabels(
    availableLabelWidth: Dp,
    labelWidths: List<Dp>,
    policy: BeamUi.AdaptivePolicy
): Boolean {
    if (labelWidths.isEmpty()) return false
    if (policy.isExtremeFontScale) return false
    return labelWidths.all { it <= availableLabelWidth }
}

/**
 * Width a single destination can give its label, derived from the nav pill's
 * inner width. Narrow items are capped by the selected-container width because
 * the label is laid out inside that container.
 */
internal fun bottomNavLabelAvailableWidth(
    navPillInnerWidth: Dp,
    destinationCount: Int,
    useWideItems: Boolean,
    itemHorizontalPadding: Dp = BeamUi.space6
): Dp {
    if (destinationCount <= 0) return Dp.Hairline
    val slotWidth = navPillInnerWidth / destinationCount
    val containerWidth = if (useWideItems) {
        slotWidth
    } else {
        minOf(slotWidth, BeamUi.bottomNavSelectedItemWidth)
    }
    return (containerWidth - itemHorizontalPadding * 2).coerceAtLeast(Dp.Hairline)
}
