package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun FolderRowSelector(
    selectedFolderName: String?,
    onClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Text(
            text = stringResource(R.string.review_folder_label),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(BeamRadius.md),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.inputHeight)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (selectedFolderName != null) BeamIcons.Folder else BeamIcons.FolderSelected,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(BeamUi.space12))
                Text(
                    text = selectedFolderName ?: stringResource(R.string.no_folder),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = BeamIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
