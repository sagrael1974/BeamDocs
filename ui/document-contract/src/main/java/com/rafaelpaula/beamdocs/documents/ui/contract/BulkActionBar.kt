package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.layout.cappedShellLabelStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** Test tag of the selection bar's pill. */
const val SelectionBarPillTag = "selection_bar_pill"

/**
 * Bulk actions for document selection mode, in the bottom shell where the tabs were.
 *
 * Redesign B since step 2 slice 2.3b: the shell's slot wraps the bar in its `ShellTheme`, so the bar
 * and its More sheet render `BeamScreen.Shell` (`docs/design.md` -> Screen opt-in (step 2),
 * invariant 4). The bar is a pill like the tabs' - `bottom-nav-container`, fully rounded, lifted
 * like Scan, at least [BeamUi.shellNavBarMinHeight] high, [BeamUi.shellEdgeMargin] from the sides
 * and [BeamUi.shellBottomMargin] above the inset, so both layers stand on the same line - with
 * the three actions in `selection-bar-content`: no fill, no outline, no caption.
 *
 * Every action always shows its icon and its label, the B `label-medium` in bold, growing with the
 * font scale up to the tabs' cap ([cappedShellLabelStyle]). When three equal columns cannot hold
 * the translated labels, the bar switches to three full-width rows with the icon beside the text
 * and rounds its corners by [BeamUi.shellNavCompactRadius]; it never shrinks type, ellipsizes or
 * drops a label. Height may grow, which is safe because both shell layers stay measured inside
 * `BottomShellSlot`. The selected count and the exit from selection live in the top bar; `Usuń`
 * lives in the More sheet, the only place that carries the error accent.
 */
@Composable
fun BulkActionBar(
    onMoveClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Keyed on enabled: the bar stays composed outside selection mode, so leaving it must drop an
    // open sheet rather than show it again on the next selection.
    val moreSheet = remember(enabled) { BulkSelectionMoreSheetState() }
    val actions = bulkActions(
        onMoveClick = onMoveClick,
        onShareClick = onShareClick,
        onMoreClick = moreSheet::open
    )
    if (enabled) {
        BulkSelectionMoreSheet(state = moreSheet, onDeleteClick = onDeleteClick)
    }
    val appearance = selectionBarAppearance()
    val wrapWidths = rememberWidestWordWidths(actions.map { it.label }, appearance.labelStyle)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = BeamUi.shellEdgeMargin, end = BeamUi.shellEdgeMargin, bottom = BeamUi.shellBottomMargin)
    ) {
        val layout = bulkActionLayoutFor(
            availableWidth = maxWidth - BeamUi.selectionBarPadding * 2,
            minimumLabelWidths = wrapWidths
        )
        val pillShape = if (layout == BulkActionLayout.ThreeRows) {
            RoundedCornerShape(BeamUi.shellNavCompactRadius)
        } else {
            RoundedCornerShape(percent = 50)
        }
        Box(
            modifier = Modifier
                .testTag(SelectionBarPillTag)
                .fillMaxWidth()
                .heightIn(min = BeamUi.shellNavBarMinHeight)
                .shadow(elevation = BeamUi.fabElevation, shape = pillShape, clip = false)
                .background(BeamColors.current.bottomNavContainer, pillShape)
                .padding(BeamUi.selectionBarPadding),
            contentAlignment = Alignment.Center,
            propagateMinConstraints = true
        ) {
            when (layout) {
                BulkActionLayout.ThreeColumns -> BulkActionColumns(actions, enabled, appearance)
                BulkActionLayout.ThreeRows -> BulkActionRows(actions, enabled, appearance)
            }
        }
    }
}

/** How the bulk actions are arranged once their translated labels are measured. */
internal enum class BulkActionLayout {
    /** Three equal columns, icon above a label that may wrap onto more lines. */
    ThreeColumns,

    /** Three full-width rows, icon beside the label. */
    ThreeRows
}

/**
 * Labels are never optional. An equal column is usable when it keeps the
 * minimum touch target and can hold the longest unbreakable part of every
 * label; shorter words simply wrap onto a second line. Otherwise the actions
 * become full-width rows, which always have room for the whole label.
 *
 * @param availableWidth the width inside the pill's padding.
 * @param minimumLabelWidths width of the widest single word per label plus the
 *   button's own padding, which is the narrowest column that can render the label
 *   without clipping it.
 */
internal fun bulkActionLayoutFor(
    availableWidth: Dp,
    minimumLabelWidths: List<Dp>,
    actionGap: Dp = BeamUi.selectionBarActionGap,
    minimumActionWidth: Dp = BeamUi.minTouchTarget
): BulkActionLayout {
    if (minimumLabelWidths.isEmpty()) return BulkActionLayout.ThreeRows
    val actionWidth =
        (availableWidth - actionGap * (minimumLabelWidths.size - 1)) / minimumLabelWidths.size
    val fitsColumns = actionWidth >= minimumActionWidth &&
        minimumLabelWidths.all { it <= actionWidth }
    return if (fitsColumns) BulkActionLayout.ThreeColumns else BulkActionLayout.ThreeRows
}

/**
 * The bar's look in the design provided (Redesign B inside the shell): `selection-bar-content`
 * ink, a [BeamUi.selectionBarIconSize] icon, the bold `label-medium` under the shell's label cap,
 * and fully rounded buttons. The stacked icon and label take no vertical padding of their own:
 * each column fills the pill's height, at least 48 dp.
 */
@Composable
private fun selectionBarAppearance(): BulkActionAppearance = BulkActionAppearance(
    iconSize = BeamUi.selectionBarIconSize,
    labelStyle = cappedShellLabelStyle(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)),
    tint = BeamColors.current.selectionBarContent,
    shape = RoundedCornerShape(percent = 50),
    verticalPadding = Dp.Hairline
)

/**
 * The widest single word of each label in [style], the style the bar renders with, plus a column's
 * horizontal padding: the narrowest column that holds the label without breaking a word.
 */
@Composable
private fun rememberWidestWordWidths(labels: List<String>, style: TextStyle): List<Dp> {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, density, style) {
        labels.map { label ->
            val widestWord = label.split(' ')
                .filter { it.isNotBlank() }
                .maxOfOrNull { word ->
                    textMeasurer.measure(
                        text = AnnotatedString(word),
                        style = style,
                        maxLines = 1,
                        softWrap = false
                    ).size.width
                } ?: 0
            with(density) { widestWord.toDp() + BeamUi.space4 * 2 }
        }
    }
}

@Composable
private fun BulkActionColumns(
    actions: List<BulkAction>,
    enabled: Boolean,
    appearance: BulkActionAppearance
) {
    // Every column as tall as the tallest, and at least the pill's inner height.
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.selectionBarActionGap)
    ) {
        actions.forEach { action ->
            BulkActionStacked(
                action = action,
                enabled = enabled,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                appearance = appearance
            )
        }
    }
}

@Composable
private fun BulkActionRows(
    actions: List<BulkAction>,
    enabled: Boolean,
    appearance: BulkActionAppearance
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4, Alignment.CenterVertically)
    ) {
        actions.forEach { action ->
            BulkActionSurface(
                action = action,
                enabled = enabled,
                tint = appearance.tint,
                shape = appearance.shape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        modifier = Modifier.size(appearance.iconSize),
                        tint = appearance.tint
                    )
                    Spacer(Modifier.width(BeamUi.space8))
                    BulkActionLabel(
                        label = action.label,
                        style = appearance.labelStyle,
                        tint = appearance.tint,
                        textAlign = TextAlign.Start
                    )
                }
            }
        }
    }
}
