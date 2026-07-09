package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderOptionsBottomSheet(
    folderName: String,
    documentCount: Int,
    isPinned: Boolean,
    onTogglePinned: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space16)
                .padding(bottom = BeamUi.space20)
        ) {
            Text(
                text = folderName,
                style = MaterialTheme.typography.titleMedium,
                color = BeamColors.current.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pluralStringResource(
                    R.plurals.folder_document_count,
                    documentCount,
                    documentCount
                ),
                modifier = Modifier.padding(top = BeamUi.space4, bottom = BeamUi.space8),
                style = MaterialTheme.typography.bodyMedium,
                color = BeamColors.current.textSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            FolderOptionAction(
                icon = Icons.Default.PushPin,
                label = stringResource(
                    if (isPinned) R.string.folder_unpin else R.string.folder_pin
                ),
                onClick = onTogglePinned
            )
            FolderOptionAction(
                icon = Icons.Default.Edit,
                label = stringResource(R.string.rename),
                onClick = onRename
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = BeamUi.space8),
                color = BeamColors.current.borderSoft
            )
            FolderOptionAction(
                icon = Icons.Default.DeleteOutline,
                label = stringResource(R.string.delete),
                onClick = onDelete,
                destructive = true
            )
        }
    }
}

@Composable
private fun FolderOptionAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    BeamMenuRow(
        icon = icon,
        label = label,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        isDestructive = destructive
    )
}
