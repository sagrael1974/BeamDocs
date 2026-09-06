package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
/**
 * The labelled navigation shell's responsive composition. The labels are
 * measured before picking a layout: hiding, abbreviating or ellipsizing a
 * destination is not an allowed fallback.
 */
internal enum class BottomNavLayout {
    FourColumns,
    TwoByTwo,
    FullWidthRows
}

internal fun bottomNavLayoutFor(
    singleColumnLabelWidth: Dp,
    twoColumnLabelWidth: Dp,
    fullRowLabelWidth: Dp,
    labelWidths: List<Dp>
): BottomNavLayout = when {
    labelWidths.isEmpty() -> BottomNavLayout.FullWidthRows
    labelWidths.all { it <= singleColumnLabelWidth } -> BottomNavLayout.FourColumns
    labelWidths.all { it <= twoColumnLabelWidth } -> BottomNavLayout.TwoByTwo
    // Full-width rows deliberately allow wrapping in the composable. This is
    // the last supported layout before content would become unusable.
    else -> BottomNavLayout.FullWidthRows
}

/**
 * Width a single destination can give its label, derived from the nav pill's
 * inner width. Narrow items are capped by the selected-container width because
 * the label is laid out inside that container.
 */
internal fun bottomNavLabelAvailableWidth(
    navPillInnerWidth: Dp,
    columnCount: Int,
    itemHorizontalPadding: Dp = BeamUi.space6
): Dp {
    if (columnCount <= 0) return Dp.Hairline
    return (navPillInnerWidth / columnCount - itemHorizontalPadding * 2)
        .coerceAtLeast(Dp.Hairline)
}
