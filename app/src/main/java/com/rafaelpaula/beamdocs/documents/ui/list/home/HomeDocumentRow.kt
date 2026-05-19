package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditOff
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamThumbnail
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeDocumentRow(
    document: DocumentUiModel,
    thumbnailSize: Dp = BeamUi.thumbnailCompact, // fallback if not provided
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BeamThumbnail(
            thumbnailUri = document.thumbnailUri,
            size = BeamUi.buttonHeight,
            hasSignature = document.isSignedCopy
        )
        Spacer(Modifier.width(BeamUi.space12))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PdfBadge()
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = document.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(BeamUi.space4))
            val ocrStatusText = ocrStatusLabelRes(document.ocrStatus)?.let { stringResource(it) }
            Text(
                text = listOfNotNull(
                    document.formattedDate,
                    pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)
                ).joinToString(" - "),
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(BeamUi.space4))
            Row(
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DocumentInfoPill(
                    text = document.folderName ?: stringResource(R.string.unfiled_documents),
                    leadingIcon = Icons.Default.Folder
                )
                ocrStatusText?.let { status ->
                    DocumentInfoPill(text = status)
                }
            }
        }
        Spacer(Modifier.width(BeamUi.space8))
        HomeDocumentMenu(document = document, onAction = onAction)
    }
}

private fun ocrStatusLabelRes(status: OcrStatus): Int? = when (status) {
    OcrStatus.NONE -> null
    OcrStatus.PENDING -> R.string.ocr_status_pending
    OcrStatus.PROCESSING -> R.string.ocr_status_running
    OcrStatus.DONE -> R.string.ocr_status_done
    OcrStatus.NO_TEXT,
    OcrStatus.FAILED -> null
}

@Composable
private fun DocumentInfoPill(
    text: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.28f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(0.5.dp, BeamSurface.borderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Spacer(Modifier.width(BeamUi.space4))
            }
            Text(
                text = text,
                style = BeamType.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HomeDocumentMenu(
    document: DocumentUiModel,
    onAction: (DocumentsAction) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { showMenu = true }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Document options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, containerColor = BeamSurface.surfaceFloating) {
            if (!document.isSignedCopy) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_sign_now)) },
                    onClick = {
                        showMenu = false
                        onAction(DocumentsAction.SignNow(document.id))
                    },
                    leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (document.requiresSignature) {
                                    R.string.action_remove_to_sign
                                } else {
                                    R.string.action_mark_to_sign
                                }
                            )
                        )
                    },
                    onClick = {
                        showMenu = false
                        onAction(
                            if (document.requiresSignature) {
                                DocumentsAction.RemoveRequiresSignature(document.id)
                            } else {
                                DocumentsAction.MarkRequiresSignature(document.id)
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (document.requiresSignature) Icons.Default.EditOff else Icons.Default.Edit,
                            contentDescription = null
                        )
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = BeamUi.space4), thickness = 0.5.dp, color = BeamSurface.borderSubtle)
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.ShareClick(document))
                },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete)) },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.DeleteClick(document.id))
                },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
            )
        }
    }
}

@Composable
internal fun PdfBadge() {
    Text(
        text = "PDF",
        modifier = Modifier
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                shape = RoundedCornerShape(BeamRadius.xs)
            )
            .padding(horizontal = BeamUi.space4, vertical = 1.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
        style = BeamType.caption,
        fontWeight = FontWeight.Bold
    )
}
