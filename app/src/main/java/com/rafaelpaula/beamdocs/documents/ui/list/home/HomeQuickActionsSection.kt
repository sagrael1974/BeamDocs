package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeQuickActionsSection(
    onImportClick: () -> Unit,
    onNewFolderClick: () -> Unit,
    onSignClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    compactLabels: Boolean = false
) {
    if (showTitle) {
        BeamSectionHeader(title = stringResource(R.string.quick_actions_title))
        Spacer(Modifier.height(BeamUi.space12))
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        QuickActionChip(
            label = stringResource(
                if (compactLabels) R.string.quick_action_import_compact else R.string.empty_import_action
            ),
            icon = Icons.Default.UploadFile,
            onClick = onImportClick,
            modifier = Modifier.weight(1f)
        )
        QuickActionChip(
            label = stringResource(
                if (compactLabels) R.string.quick_action_folder_compact else R.string.quick_action_new_folder
            ),
            icon = Icons.Default.CreateNewFolder,
            onClick = onNewFolderClick,
            modifier = Modifier.weight(1f)
        )
        QuickActionChip(
            label = stringResource(
                if (compactLabels) R.string.quick_action_sign_compact else R.string.quick_action_sign
            ),
            icon = Icons.Default.Draw,
            onClick = onSignClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(BeamUi.minTouchTarget)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(BeamRadius.pill),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f),
        contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space8),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.96f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = label,
                modifier = Modifier.basicMarquee(),
                style = BeamType.buttonLabel,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
