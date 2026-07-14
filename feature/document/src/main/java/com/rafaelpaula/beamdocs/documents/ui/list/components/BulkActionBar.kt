package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BulkActionBar(
    onMoveClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val shellHeight = if (density.fontScale >= 1.7f) {
        BeamUi.bottomNavLargeTextShellHeight
    } else {
        BeamUi.bottomNavShellHeight
    }
    val actionLabels = listOf(
        stringResource(R.string.bulk_action_move),
        stringResource(R.string.bulk_action_share),
        stringResource(R.string.bulk_action_delete)
    )
    val textMeasurer = rememberTextMeasurer()
    val actionLabelStyle = MaterialTheme.typography.labelMedium
    val actionLabelWidths = remember(actionLabels, density, actionLabelStyle) {
        actionLabels.map { label ->
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = actionLabelStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp() + BeamUi.space8
            }
        }
    }
    val palette = BeamColors.current
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = BeamUi.space16,
                top = BeamUi.space8,
                end = BeamUi.space16,
                bottom = BeamUi.space12
            ),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .height(shellHeight)
                .shadow(BeamElevation.raised, shellShape, clip = false)
                .background(
                    if (palette.isDark) {
                        BeamSurface.bottomNavigationContainer.copy(alpha = 0.86f)
                    } else {
                        BeamSurface.bottomNavigationContainer
                    },
                    shellShape
                )
                .border(
                    width = BeamUi.borderHairline,
                    color = palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.56f else 0.86f),
                    shape = shellShape
                )
                // Keep the visible shell at the exact height negotiated by
                // BottomShellSlot. Vertical inner padding would shrink this
                // BoxWithConstraints child and shift its visual bounds.
                .padding(horizontal = BeamUi.space6),
        ) {
            val showLabels = shouldShowBulkActionLabels(
                availableWidth = maxWidth,
                labelWidths = actionLabelWidths
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                BulkActionButton(
                    icon = BeamIcons.Folder,
                    label = actionLabels[0],
                    contentDescription = stringResource(R.string.cd_move_to_folder),
                    showLabel = showLabels,
                    onClick = onMoveClick,
                    enabled = enabled
                )
                BulkActionButton(
                    icon = BeamIcons.Share,
                    label = actionLabels[1],
                    contentDescription = stringResource(R.string.cd_bulk_share),
                    showLabel = showLabels,
                    onClick = onShareClick,
                    enabled = enabled
                )
                BulkActionButton(
                    icon = BeamIcons.Delete,
                    label = actionLabels[2],
                    contentDescription = stringResource(R.string.cd_delete_selected),
                    showLabel = showLabels,
                    onClick = onDeleteClick,
                    enabled = enabled,
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/**
 * Labels are an enhancement, never a reason to grow the shared bottom-shell
 * footprint. Every label must fit in its equal action column without wrapping
 * or ellipsis; otherwise the bar deliberately switches to icon-only actions.
 */
internal fun shouldShowBulkActionLabels(
    availableWidth: Dp,
    labelWidths: List<Dp>,
    actionGap: Dp = BeamUi.space8,
    minimumActionWidth: Dp = BeamUi.minTouchTarget
): Boolean {
    if (labelWidths.isEmpty()) return false
    val actionWidth = (availableWidth - actionGap * (labelWidths.size - 1)) / labelWidths.size
    return actionWidth >= minimumActionWidth && labelWidths.all { it <= actionWidth }
}

@Composable
private fun RowScope.BulkActionButton(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    showLabel: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = BeamUi.buttonHeight)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        color = Color.Transparent,
        contentColor = tint
    ) {
        Column(
            modifier = Modifier.padding(horizontal = BeamUi.space4, vertical = BeamUi.space4),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(BeamUi.iconMd),
                tint = tint
            )
            if (showLabel) {
                androidx.compose.foundation.layout.Spacer(Modifier.height(BeamUi.space4))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = tint,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
