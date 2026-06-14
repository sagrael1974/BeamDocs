package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BulkActionBar(
    selectedCount: Int,
    onMoveClick: () -> Unit,
    onShareClick: () -> Unit,
    onMarkToSignClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val useStackedActions = LocalDensity.current.fontScale >= 1.5f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
        color = BeamSurface.surfaceFloating,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = BeamElevation.floating,
        shadowElevation = BeamElevation.floating,
        shape = RoundedCornerShape(BeamRadius.lg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space12),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Text(
                text = stringResource(R.string.selection_count, selectedCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (useStackedActions) {
                Row(horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                    BulkActionButton(
                        icon = Icons.AutoMirrored.Filled.DriveFileMove,
                        label = stringResource(R.string.bulk_action_move),
                        contentDescription = stringResource(R.string.cd_move_to_folder),
                        onClick = onMoveClick
                    )
                    BulkActionButton(
                        icon = Icons.Default.Share,
                        label = stringResource(R.string.bulk_action_share),
                        contentDescription = stringResource(R.string.cd_bulk_share),
                        onClick = onShareClick
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                    BulkActionButton(
                        icon = Icons.Default.Draw,
                        label = stringResource(R.string.bulk_action_mark_to_sign),
                        contentDescription = stringResource(R.string.cd_bulk_mark_to_sign),
                        onClick = onMarkToSignClick
                    )
                    BulkActionButton(
                        icon = Icons.Default.Delete,
                        label = stringResource(R.string.bulk_action_delete),
                        contentDescription = stringResource(R.string.cd_delete_selected),
                        onClick = onDeleteClick,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                    BulkActionButton(
                        icon = Icons.AutoMirrored.Filled.DriveFileMove,
                        label = stringResource(R.string.bulk_action_move),
                        contentDescription = stringResource(R.string.cd_move_to_folder),
                        onClick = onMoveClick
                    )
                    BulkActionButton(
                        icon = Icons.Default.Share,
                        label = stringResource(R.string.bulk_action_share),
                        contentDescription = stringResource(R.string.cd_bulk_share),
                        onClick = onShareClick
                    )
                    BulkActionButton(
                        icon = Icons.Default.Draw,
                        label = stringResource(R.string.bulk_action_mark_to_sign),
                        contentDescription = stringResource(R.string.cd_bulk_mark_to_sign),
                        onClick = onMarkToSignClick
                    )
                    BulkActionButton(
                        icon = Icons.Default.Delete,
                        label = stringResource(R.string.bulk_action_delete),
                        contentDescription = stringResource(R.string.cd_delete_selected),
                        onClick = onDeleteClick,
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
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = BeamUi.minTouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(BeamRadius.md),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = tint
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(BeamUi.iconMd),
                tint = tint
            )
            Spacer(Modifier.width(BeamUi.space4))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
