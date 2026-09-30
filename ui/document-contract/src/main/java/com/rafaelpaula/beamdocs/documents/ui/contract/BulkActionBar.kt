package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * Bulk actions for document selection mode.
 *
 * Every action always shows its icon and its label. When three equal columns
 * cannot hold the translated labels, the bar switches to three full-width rows
 * with the icon beside the text; it never shrinks type, ellipsizes or drops a
 * label. Height may grow, which is safe because both shell layers stay measured
 * inside `BottomShellSlot`.
 *
 * In light mode the bar is a calm floating surface; in dark mode it has no surface of its own and
 * sits flat on the shell's graphite like the tabs (2026-09-30). No selection fill, outline or caption.
 * The selected count and the exit from selection live in the top bar. It offers
 * `Udostępnij`, `Przenieś` and `Więcej`, all in the same ink; `Usuń` lives in the
 * More sheet, the only place that carries the error accent.
 */
@Composable
fun BulkActionBar(
    onMoveClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val minimumShellHeight = if (density.fontScale >= 1.7f) {
        BeamUi.bottomNavLargeTextSlotHeight
    } else {
        BeamUi.bottomNavSlotHeight
    }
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
    val textMeasurer = rememberTextMeasurer()
    val actionLabelStyle = bulkActionLabelStyle
    val labels = actions.map { it.label }
    val wrapWidths = remember(labels, density, actionLabelStyle) {
        labels.map { label ->
            val widestWord = label.split(' ')
                .filter { it.isNotBlank() }
                .maxOfOrNull { word ->
                    textMeasurer.measure(
                        text = AnnotatedString(word),
                        style = actionLabelStyle,
                        maxLines = 1,
                        softWrap = false
                    ).size.width
                } ?: 0
            with(density) { widestWord.toDp() + BeamUi.space8 }
        }
    }
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    val floats = !BeamColors.current.isDark

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space16),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .heightIn(min = minimumShellHeight)
                .then(
                    if (floats) {
                        Modifier
                            .shadow(BeamElevation.raised, shellShape, clip = false)
                            .background(BeamSurface.surfaceFloating, shellShape)
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = BeamUi.space6, vertical = BeamUi.space6),
            contentAlignment = Alignment.Center
        ) {
            val layout = bulkActionLayoutFor(
                availableWidth = maxWidth,
                minimumLabelWidths = wrapWidths
            )
            when (layout) {
                BulkActionLayout.ThreeColumns -> BulkActionColumns(
                    actions = actions,
                    enabled = enabled
                )

                BulkActionLayout.ThreeRows -> BulkActionRows(
                    actions = actions,
                    enabled = enabled
                )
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
 * @param minimumLabelWidths width of the widest single word per label, which is
 *   the narrowest column that can render the label without clipping it.
 */
internal fun bulkActionLayoutFor(
    availableWidth: Dp,
    minimumLabelWidths: List<Dp>,
    actionGap: Dp = BeamUi.space8,
    minimumActionWidth: Dp = BeamUi.minTouchTarget
): BulkActionLayout {
    if (minimumLabelWidths.isEmpty()) return BulkActionLayout.ThreeRows
    val actionWidth =
        (availableWidth - actionGap * (minimumLabelWidths.size - 1)) / minimumLabelWidths.size
    val fitsColumns = actionWidth >= minimumActionWidth &&
        minimumLabelWidths.all { it <= actionWidth }
    return if (fitsColumns) BulkActionLayout.ThreeColumns else BulkActionLayout.ThreeRows
}

internal data class BulkAction(
    val icon: ImageVector,
    val label: String,
    val contentDescription: String,
    val onClick: () -> Unit
)

/** The three selection actions in reading order, shared by the bottom bar and the rail. */
@Composable
internal fun bulkActions(
    onMoveClick: () -> Unit,
    onShareClick: () -> Unit,
    onMoreClick: () -> Unit
): List<BulkAction> = listOf(
    BulkAction(
        icon = BeamIcons.Share,
        label = stringResource(R.string.bulk_action_share),
        contentDescription = stringResource(R.string.cd_bulk_share),
        onClick = onShareClick
    ),
    BulkAction(
        icon = BeamIcons.Folder,
        label = stringResource(R.string.bulk_action_move_short),
        contentDescription = stringResource(R.string.bulk_action_move),
        onClick = onMoveClick
    ),
    BulkAction(
        icon = BeamIcons.MoreHorizontal,
        label = stringResource(R.string.bulk_action_more),
        contentDescription = stringResource(R.string.cd_bulk_more),
        onClick = onMoreClick
    )
)

@Composable
private fun BulkActionColumns(
    actions: List<BulkAction>,
    enabled: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        actions.forEach { action ->
            BulkActionColumn(action = action, enabled = enabled)
        }
    }
}

@Composable
private fun BulkActionRows(
    actions: List<BulkAction>,
    enabled: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        actions.forEach { action ->
            BulkActionRow(action = action, enabled = enabled)
        }
    }
}

@Composable
private fun RowScope.BulkActionColumn(
    action: BulkAction,
    enabled: Boolean
) {
    BulkActionStacked(action = action, enabled = enabled, modifier = Modifier.weight(1f))
}

/**
 * One action with its icon above its label: a column of the bar, or a step down the rail. The icon
 * is the tabs' size, so swapping the shell layers does not shrink the glyphs.
 */
@Composable
internal fun BulkActionStacked(
    action: BulkAction,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = BeamColors.current.text
    BulkActionSurface(
        action = action,
        enabled = enabled,
        tint = tint,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = BeamUi.space4, vertical = BeamUi.space4),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.bottomNavIconSize),
                tint = tint
            )
            Spacer(Modifier.height(BeamUi.space4))
            BulkActionLabel(
                label = action.label,
                tint = tint,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ColumnScope.BulkActionRow(
    action: BulkAction,
    enabled: Boolean
) {
    val tint = BeamColors.current.text
    BulkActionSurface(
        action = action,
        enabled = enabled,
        tint = tint,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconMd),
                tint = tint
            )
            Spacer(Modifier.width(BeamUi.space8))
            BulkActionLabel(
                label = action.label,
                tint = tint,
                textAlign = TextAlign.Start
            )
        }
    }
}

@Composable
private fun BulkActionSurface(
    action: BulkAction,
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .clickable(enabled = enabled, role = Role.Button, onClick = action.onClick)
            // One node per action: the icon is decorative and the name may be longer than the
            // visible label, as `Przenieś` is announced as `Przenieś do folderu`.
            .semantics { contentDescription = action.contentDescription },
        color = Color.Transparent,
        contentColor = tint,
        content = content
    )
}

@Composable
private fun BulkActionLabel(
    label: String,
    tint: Color,
    textAlign: TextAlign
) {
    Text(
        text = label,
        style = bulkActionLabelStyle,
        color = tint,
        textAlign = textAlign
    )
}

/**
 * The unselected tab label's style, so swapping the shell layers keeps the type size. The column
 * width check measures with it too.
 */
private val bulkActionLabelStyle: TextStyle
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
