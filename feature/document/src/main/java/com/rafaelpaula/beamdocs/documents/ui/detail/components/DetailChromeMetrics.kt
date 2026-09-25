package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.layout.beamLabelledBarLayoutFor
import com.rafaelpaula.beamdocs.core.ui.layout.beamLabelledBarRowCount
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

internal val DetailBottomRailMaxWidth = 520.dp
internal val DetailOcrDockSlotMinHeight = 56.dp

/** Between the OCR dock and the action rail below it. */
internal val DetailOcrDockToRailGap = BeamUi.space8

/** The OCR action's label wraps rather than cutting its action or word count. */
internal const val DetailOcrChipMaxLines = 2
internal val DetailOcrChipVerticalPadding = BeamUi.space4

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
)

/**
 * Derived from ambient values only — font scale, window width, the OCR label's
 * line height and the four measured labels — so every call site computes the
 * same chrome without the screen having to thread it through the tree.
 */
@Composable
internal fun rememberDetailBottomChrome(): DetailBottomChrome {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val ocrLineHeight = with(density) { MaterialTheme.typography.labelMedium.lineHeight.toDp() }
    val ocrDockSlotHeight = detailOcrDockSlotHeight(ocrLineHeight)
    val labelWidths = rememberDetailRailLabelWidths(detailRailActionLabels())
    val windowWidth = LocalConfiguration.current.screenWidthDp.dp
    val workspace = rememberDetailWorkspaceLayout()
    val railRoom = if (workspace.isSideBySide) workspace.sideColumnWidth else windowWidth
    val layout = detailDockLayoutFor(
        railInnerWidth = detailRailInnerWidth(railRoom),
        labelWidths = labelWidths
    )
    return DetailBottomChrome(
        dockLayout = layout,
        ocrDockSlotHeight = ocrDockSlotHeight,
        railHeight = detailBottomRailShellHeight(fontScale, layout),
        signingChromeHeight = detailSigningBottomChromeHeight(fontScale, layout, ocrDockSlotHeight)
    )
}

/**
 * The OCR dock always reserves a two-line action, so a label that wraps at a
 * large text scale neither overlaps the rail nor moves the page when signing
 * starts. [chipLineHeight] is the label's line height in dp, which already
 * carries the platform's (non-linear) font scaling.
 */
internal fun detailOcrDockSlotHeight(chipLineHeight: Dp): Dp =
    (chipLineHeight * DetailOcrChipMaxLines + DetailOcrChipVerticalPadding * 2 + BeamUi.space8)
        .coerceAtLeast(DetailOcrDockSlotMinHeight)

/**
 * Room the rail's rows actually have: the width the rail is laid out in - the
 * window, or the column beside the page - minus the rail's own margins, capped
 * at the shell's maximum width, minus the shell's inner padding.
 */
internal fun detailRailInnerWidth(availableWidth: Dp): Dp =
    ((availableWidth - BeamUi.space16 * 2).coerceAtMost(DetailBottomRailMaxWidth) - BeamUi.space6 * 2)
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
 * Detail: OCR dock, the gap before the rail, and the full-width action rail.
 * Keeping this value here makes the cross-feature contract explicit without
 * making signatures depend on document UI implementation details.
 */
internal fun detailSigningBottomChromeHeight(
    fontScale: Float,
    layout: BeamLabelledBarLayout = BeamLabelledBarLayout.SingleRow,
    ocrDockSlotHeight: Dp = DetailOcrDockSlotMinHeight
): Dp =
    ocrDockSlotHeight +
        DetailOcrDockToRailGap +
        detailBottomRailShellHeight(fontScale, layout) +
        BeamUi.space12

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
