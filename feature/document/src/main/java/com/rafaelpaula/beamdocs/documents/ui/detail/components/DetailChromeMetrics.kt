package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.layout.beamLabelledBarLayoutFor
import com.rafaelpaula.beamdocs.core.ui.layout.beamLabelledBarRowCount
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

internal val DetailBottomRailMaxWidth = 520.dp
/** The OCR row's height on one line (board `B-Podglad`: 60 dp, round ends). */
internal val DetailOcrRowMinHeight = BeamUi.space48 + BeamUi.space12

/** The editor's docked bar's inner margins: beside its buttons, and above them under its top edge. */
internal val DetailRailSideMargin = BeamUi.space16
internal val DetailRailTopMargin = BeamUi.space8

/**
 * The reading dock's floating capsule (`podglad-b-screen`, board `B-Podglad`, scope F33): [DetailDockSideMargin]
 * from the sides, [DetailDockBottomMargin] above the navigation-bar inset, [DetailDockPadding] inside, at least
 * [DetailDockMinHeight] high, rounded by [DetailDockRadius] on one row and [DetailDockTwoRowRadius] on two. The
 * geometry is Detail's own; the fill and lift come from `beamTabPillSurface`, as the shell's tab pill's do.
 */
internal val DetailDockSideMargin = BeamUi.space12
internal val DetailDockBottomMargin = BeamUi.space20
internal val DetailDockPadding = BeamUi.space8
internal val DetailDockMinHeight = BeamUi.space40 * 2
internal val DetailDockRadius = BeamUi.space40
internal val DetailDockTwoRowRadius = BeamUi.space24 + BeamUi.space4

/** Between the OCR dock and the action rail below it. */
internal val DetailOcrDockToRailGap = BeamUi.space8

/** The OCR action's label wraps rather than cutting its action or word count. */
internal const val DetailOcrChipMaxLines = 2

/** Above and below a wrapped OCR label; the row's 60 dp minimum centres its 44 dp circle. */
internal val DetailOcrRowVerticalPadding = BeamUi.space4

/** How many actions the detail dock carries: share, sign, remind, more. */
internal const val DetailRailActionCount = 4

/**
 * The dock's composition and the height every neighbour has to reserve for it.
 *
 * The rail reflows instead of dropping its labels, so its height is no longer a
 * constant: it follows the layout the measured labels allow. Everything that
 * reserves room for the bottom chrome — the in-place signing action bar, the
 * snackbar, the opening placeholder — reads the same value from here.
 */
@Immutable
internal data class DetailBottomChrome(
    val dockLayout: BeamLabelledBarLayout,
    val ocrDockSlotHeight: Dp,
    val railHeight: Dp,
    val signingChromeHeight: Dp
) {
    /** The whole dock: the room above the capsule, the capsule and its margin above the navigation bar. */
    val dockHeight: Dp
        get() = signingChromeHeight - ocrDockSlotHeight
}

/** Reads the screen-owned measurements; consumers never measure labels themselves. */
@Composable
internal fun rememberDetailBottomChrome(): DetailBottomChrome =
    LocalDetailLayoutMetrics.current.bottomChrome

/**
 * The OCR dock always reserves a two-line action, so a label that wraps at a
 * large text scale neither overlaps the rail nor moves the page when signing
 * starts. [chipLineHeight] is the label's line height in dp, which already
 * carries the platform's (non-linear) font scaling. The row never drops under
 * its board height [DetailOcrRowMinHeight].
 */
internal fun detailOcrDockSlotHeight(chipLineHeight: Dp): Dp =
    // space8 of slack: a laid-out paragraph is a few dp taller than its line heights.
    (chipLineHeight * DetailOcrChipMaxLines + DetailOcrRowVerticalPadding * 2 + BeamUi.space8)
        .coerceAtLeast(DetailOcrRowMinHeight)

/**
 * Room the dock's rows actually have: the width the dock is laid out in - the
 * window, or the column beside the page - minus the capsule's side margins, capped
 * at the rows' maximum width, minus the capsule's padding on each side.
 */
internal fun detailRailInnerWidth(availableWidth: Dp): Dp =
    ((availableWidth - DetailDockSideMargin * 2).coerceAtMost(DetailBottomRailMaxWidth) - DetailDockPadding * 2)
        .coerceAtLeast(Dp.Hairline)

/**
 * The dock never hides a label. A row that cannot hold four labelled actions —
 * a long translation, a large font scale, a narrow window — becomes two rows of
 * two, which is also the last layout the dock uses: with the label budget
 * doubled there is nothing left that a wrapped label cannot hold.
 */
internal fun detailDockLayoutFor(
    railInnerWidth: Dp,
    labelWidths: List<Dp>
): BeamLabelledBarLayout {
    val layout = beamLabelledBarLayoutFor(
        barInnerWidth = railInnerWidth,
        labelWidths = labelWidths,
        minimumItemWidth = BeamUi.minTouchTarget
    )
    return if (layout == BeamLabelledBarLayout.SingleRow) {
        BeamLabelledBarLayout.SingleRow
    } else {
        BeamLabelledBarLayout.TwoRows
    }
}

/**
 * The in-place signing editor must reserve the same bottom viewport contract as
 * Detail: OCR dock, the gap before the dock, the capsule and its margin above the
 * navigation bar. Keeping this value here makes the cross-feature contract explicit
 * without making signatures depend on document UI implementation details.
 */
internal fun detailSigningBottomChromeHeight(
    fontScale: Float,
    layout: BeamLabelledBarLayout = BeamLabelledBarLayout.SingleRow,
    ocrDockSlotHeight: Dp = DetailOcrRowMinHeight
): Dp =
    ocrDockSlotHeight +
        DetailOcrDockToRailGap +
        detailDockCapsuleHeight(fontScale, layout) +
        DetailDockBottomMargin

/** The capsule around the dock's rows: the rows, its padding above and below, never under its minimum. */
internal fun detailDockCapsuleHeight(
    fontScale: Float,
    layout: BeamLabelledBarLayout = BeamLabelledBarLayout.SingleRow
): Dp = (detailBottomRailShellHeight(fontScale, layout) + DetailDockPadding * 2).coerceAtLeast(DetailDockMinHeight)

/**
 * One row keeps exactly the height it had before the dock could reflow; each
 * further row costs another row plus the gap between them. The row height is
 * the single-row shell, which leaves a two-line label room to wrap.
 */
internal fun detailBottomRailShellHeight(
    fontScale: Float,
    layout: BeamLabelledBarLayout = BeamLabelledBarLayout.SingleRow
): Dp {
    val rows = beamLabelledBarRowCount(layout, DetailRailActionCount)
    return detailBottomRailRowHeight(fontScale) * rows + BeamUi.space4 * (rows - 1)
}

private fun detailBottomRailRowHeight(fontScale: Float): Dp =
    if (fontScale >= LargeTextFontScale) {
        BeamUi.bottomNavLargeTextShellHeight
    } else {
        BeamUi.bottomNavShellHeight
    }

private const val LargeTextFontScale = 1.7f
