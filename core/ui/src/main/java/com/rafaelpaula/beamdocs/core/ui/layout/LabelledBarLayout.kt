package com.rafaelpaula.beamdocs.core.ui.layout

import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * How a bar of labelled actions composes itself once its labels have been
 * measured. Hiding, abbreviating or ellipsizing an action is not an allowed
 * fallback: the bar reflows instead, and its host reserves the taller height.
 *
 * Three surfaces share this decision — the navigation shell, the document
 * detail dock and the PostScan Discard/Save row — so the rule lives here rather
 * than in any of them.
 */
enum class BeamLabelledBarLayout {
    /** Every action on one row. */
    SingleRow,

    /** Two rows, the actions split evenly between them. */
    TwoRows,

    /** One full-width row per action, where the label may wrap. */
    RowPerItem
}

/**
 * Picks the widest layout whose columns still hold every measured label.
 *
 * [minimumItemWidth] is the touch-target floor: a column narrower than this is
 * rejected even when its label would fit, because the action behind it would no
 * longer be comfortably hittable. Callers that have no such floor leave it at
 * its default.
 */
fun beamLabelledBarLayoutFor(
    barInnerWidth: Dp,
    labelWidths: List<Dp>,
    itemHorizontalPadding: Dp = BeamUi.space6,
    minimumItemWidth: Dp = Dp.Hairline
): BeamLabelledBarLayout {
    if (labelWidths.isEmpty()) return BeamLabelledBarLayout.RowPerItem
    val fits = { columns: Int ->
        val itemWidth = barInnerWidth / columns
        itemWidth >= minimumItemWidth &&
            labelWidths.all { label -> label <= itemWidth - itemHorizontalPadding * 2 }
    }
    return when {
        fits(labelWidths.size) -> BeamLabelledBarLayout.SingleRow
        fits(TwoRowColumns) -> BeamLabelledBarLayout.TwoRows
        // Full-width rows deliberately allow the label to wrap in the composable.
        // This is the last supported layout before content would become unusable.
        else -> BeamLabelledBarLayout.RowPerItem
    }
}

/** How many rows [layout] needs for [itemCount] actions. */
fun beamLabelledBarRowCount(layout: BeamLabelledBarLayout, itemCount: Int): Int =
    when (layout) {
        BeamLabelledBarLayout.SingleRow -> 1
        BeamLabelledBarLayout.TwoRows -> 2
        BeamLabelledBarLayout.RowPerItem -> itemCount
    }

/**
 * Width a single action can give its label, derived from the bar's inner width.
 * The label is laid out inside the item's own horizontal padding, so that
 * padding comes off both sides.
 */
fun beamLabelAvailableWidth(
    barInnerWidth: Dp,
    columnCount: Int,
    itemHorizontalPadding: Dp = BeamUi.space6
): Dp {
    if (columnCount <= 0) return Dp.Hairline
    return (barInnerWidth / columnCount - itemHorizontalPadding * 2)
        .coerceAtLeast(Dp.Hairline)
}

private const val TwoRowColumns = 2
