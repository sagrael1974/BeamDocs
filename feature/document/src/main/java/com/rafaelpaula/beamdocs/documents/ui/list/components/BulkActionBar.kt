package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    val fontScale = LocalDensity.current.fontScale
    val useStackedActions = fontScale >= 1.5f
    val shellHeight = if (fontScale >= 1.7f) {
        BeamUi.bottomNavLargeTextShellHeight
    } else {
        BeamUi.bottomNavShellHeight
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .heightIn(min = shellHeight)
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
                .padding(horizontal = BeamUi.space6, vertical = BeamUi.space8),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            if (useStackedActions) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    BulkActionButton(
                        icon = BeamIcons.Folder,
                        label = stringResource(R.string.bulk_action_move),
                        contentDescription = stringResource(R.string.cd_move_to_folder),
                        onClick = onMoveClick,
                        enabled = enabled
                    )
                    BulkActionButton(
                        icon = BeamIcons.Share,
                        label = stringResource(R.string.bulk_action_share),
                        contentDescription = stringResource(R.string.cd_bulk_share),
                        onClick = onShareClick,
                        enabled = enabled
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    BulkActionButton(
                        icon = BeamIcons.Delete,
                        label = stringResource(R.string.bulk_action_delete),
                        contentDescription = stringResource(R.string.cd_delete_selected),
                        onClick = onDeleteClick,
                        enabled = enabled,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    BulkActionButton(
                        icon = BeamIcons.Folder,
                        label = stringResource(R.string.bulk_action_move),
                        contentDescription = stringResource(R.string.cd_move_to_folder),
                        onClick = onMoveClick,
                        enabled = enabled
                    )
                    BulkActionButton(
                        icon = BeamIcons.Share,
                        label = stringResource(R.string.bulk_action_share),
                        contentDescription = stringResource(R.string.cd_bulk_share),
                        onClick = onShareClick,
                        enabled = enabled
                    )
                    BulkActionButton(
                        icon = BeamIcons.Delete,
                        label = stringResource(R.string.bulk_action_delete),
                        contentDescription = stringResource(R.string.cd_delete_selected),
                        onClick = onDeleteClick,
                        enabled = enabled,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.BulkActionButton(
    icon: ImageVector,
    label: String,
    contentDescription: String,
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
            Spacer(Modifier.height(BeamUi.space4))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint,
                maxLines = 2,
                textAlign = TextAlign.Center
            )
        }
    }
}
