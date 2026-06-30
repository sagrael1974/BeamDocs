package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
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
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(BeamRadius.lg)
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.padding(12.dp)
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

            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
                Surface(
                    color = BeamColors.current.actionDefaultContainer.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(BeamRadius.lg)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        FolderSheetAction(
                            icon = Icons.Default.PushPin,
                            title = stringResource(
                                if (isPinned) R.string.folder_unpin else R.string.folder_pin
                            ),
                            onClick = onTogglePinned
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = BeamUi.inputHeight),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)
                        )
                        FolderSheetAction(
                            icon = Icons.Default.Edit,
                            title = stringResource(R.string.rename),
                            onClick = onRename
                        )
                    }
                }
                Surface(
                    color = BeamColors.current.actionDestructiveContainer.copy(alpha = 0.46f),
                    shape = RoundedCornerShape(BeamRadius.lg),
                    border = BorderStroke(
                        BeamUi.borderHairline,
                        MaterialTheme.colorScheme.error.copy(alpha = 0.20f)
                    )
                ) {
                    FolderSheetAction(
                        icon = Icons.Default.Delete,
                        title = stringResource(R.string.delete),
                        onClick = onDelete,
                        destructive = true
                    )
                }
            }
        }
    }
}

@Composable
fun FolderSheetAction(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    val contentColor = if (destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val iconContainerColor = if (destructive) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = iconContainerColor,
            contentColor = contentColor,
            shape = RoundedCornerShape(BeamRadius.md)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(BeamUi.chipHeight)
                    .padding(BeamUi.space8)
            )
        }
        Spacer(Modifier.width(BeamUi.space16))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

