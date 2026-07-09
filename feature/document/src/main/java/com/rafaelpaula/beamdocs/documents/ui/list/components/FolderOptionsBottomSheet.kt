package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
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
                .padding(horizontal = BeamUi.sheetHorizontalPadding)
                .padding(bottom = BeamUi.bottomSheetBottomPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = BeamColors.current.surfaceMuted,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = RoundedCornerShape(BeamRadius.lg)
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.padding(BeamUi.space12)
                    )
                }
                Spacer(Modifier.width(BeamUi.space16))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folderName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.folder_document_count,
                            documentCount,
                            documentCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = BeamSurface.surfaceFloating,
                shape = RoundedCornerShape(BeamRadius.lg),
                tonalElevation = BeamElevation.none
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BeamMenuRow(
                        icon = Icons.Default.PushPin,
                        label = stringResource(
                            if (isPinned) R.string.folder_unpin else R.string.folder_pin
                        ),
                        onClick = onTogglePinned
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = BeamUi.inputHeight),
                        thickness = BeamUi.borderHairline,
                        color = BeamSurface.borderSubtle.copy(alpha = 0.55f)
                    )
                    BeamMenuRow(
                        icon = Icons.Default.Edit,
                        label = stringResource(R.string.rename),
                        onClick = onRename
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = BeamUi.inputHeight),
                        thickness = BeamUi.borderHairline,
                        color = BeamSurface.borderSubtle.copy(alpha = 0.55f)
                    )
                    BeamMenuRow(
                        icon = Icons.Default.Delete,
                        label = stringResource(R.string.delete),
                        onClick = onDelete,
                        isDestructive = true
                    )
                }
            }
        }
    }
}
