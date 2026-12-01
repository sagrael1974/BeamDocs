package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The selection actions' model and their one click and semantics implementation, shared by the
 * bottom bar ([BulkActionBar]) and the navigation rail ([BulkActionRail]). Only the look differs
 * between the two, passed in as a [BulkActionAppearance].
 */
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

/**
 * How one action looks: its icon size, label style and ink, the [shape] its ripple and focus are
 * clipped to (null: unclipped) and the [verticalPadding] around a stacked icon and label.
 */
internal class BulkActionAppearance(
    val iconSize: Dp,
    val labelStyle: TextStyle,
    val tint: Color,
    val shape: Shape?,
    val verticalPadding: Dp
)

/**
 * The rail's look, unchanged by Redesign B: the root design's `labelSmall` in medium weight, the
 * tabs' 24 dp icon and the page's text ink, no shape.
 */
internal val bulkActionRailAppearance: BulkActionAppearance
    @Composable
    @ReadOnlyComposable
    get() = BulkActionAppearance(
        iconSize = BeamUi.bottomNavIconSize,
        labelStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
        tint = BeamColors.current.text,
        shape = null,
        verticalPadding = BeamUi.space4
    )

/** One action with its icon above its label: a column of the bar, or a step down the rail. */
@Composable
internal fun BulkActionStacked(
    action: BulkAction,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    appearance: BulkActionAppearance = bulkActionRailAppearance
) {
    BulkActionSurface(
        action = action,
        enabled = enabled,
        tint = appearance.tint,
        shape = appearance.shape,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = BeamUi.space4, vertical = appearance.verticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                modifier = Modifier.size(appearance.iconSize),
                tint = appearance.tint
            )
            Spacer(Modifier.height(BeamUi.space4))
            BulkActionLabel(
                label = action.label,
                style = appearance.labelStyle,
                tint = appearance.tint,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * The one click and semantics implementation of an action: a button at least 48 dp high, one
 * node per action, its ripple clipped to [shape] when there is one.
 */
@Composable
internal fun BulkActionSurface(
    action: BulkAction,
    enabled: Boolean,
    tint: Color,
    shape: Shape?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .then(if (shape != null) Modifier.clip(shape) else Modifier)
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
internal fun BulkActionLabel(
    label: String,
    style: TextStyle,
    tint: Color,
    textAlign: TextAlign,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        style = style,
        color = tint,
        textAlign = textAlign,
        modifier = modifier
    )
}
