package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamThumbnail
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun HomeDocumentCard(
    document: DocumentUiModel,
    thumbnailSize: Dp = BeamUi.thumbnailCompact,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit = { _, _ -> }
) {
    LaunchedEffect(document.id, document.thumbnailRef, document.thumbnailUri) {
        onRequestThumbnail(document.id, document.thumbnailRef)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = BeamSurface.surfaceRaised,
        border = BorderStroke(BeamUi.borderThin, BeamSurface.borderSubtle)
    ) {
        HomeDocumentRow(
            document = document,
            thumbnailSize = thumbnailSize,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            onClick = onClick,
            onLongClick = onLongClick,
            onAction = onAction
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun HomeDocumentRow(
    document: DocumentUiModel,
    thumbnailSize: Dp = BeamUi.thumbnailCompact, // fallback if not provided
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit
) {
    val policy = BeamUi.adaptivePolicyFor(
        width = androidx.compose.ui.unit.Dp.Unspecified,
        fontScale = LocalDensity.current.fontScale
    )
    val rowSpacing = if (policy.useLargeTextRows) BeamUi.documentRowLargeTextSpacing else BeamUi.space4
    val ocrStatusText = ocrStatusLabelRes(document.ocrStatus)?.let { stringResource(it) }
    val selectionState = stringResource(
        if (isSelected) R.string.cd_document_selected else R.string.cd_document_not_selected
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (policy.useLargeTextRows) BeamUi.largeTextRowMinHeight else BeamUi.documentRowMinHeight)
            .semantics {
                selected = isSelected
                stateDescription = selectionState
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space12)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = BeamUi.minTouchTarget),
                verticalAlignment = Alignment.Top
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    BeamThumbnail(
                        thumbnailUri = document.thumbnailUri,
                        size = thumbnailSize,
                        hasSignature = document.isSignedCopy
                    )
                    if (isSelected) {
                        Surface(
                            modifier = Modifier
                                .padding(BeamUi.space4)
                                .size(BeamUi.iconMd),
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            border = BorderStroke(BeamUi.borderThin * 2, MaterialTheme.colorScheme.surface)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.padding(BeamUi.space4 / 2),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
                Spacer(Modifier.width(BeamUi.space12))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(rowSpacing)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PdfBadge()
                        Spacer(Modifier.width(BeamUi.space8))
                        Text(
                            text = document.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (policy.useLargeTextRows) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = listOfNotNull(
                            document.formattedDate,
                            pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)
                        ).joinToString(" - "),
                        style = BeamType.cardMeta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (policy.useLargeTextRows) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    DocumentInfoPills(
                        organizationLabel = document.folderName ?: stringResource(R.string.unfiled_documents),
                        requiresSignature = document.requiresSignature && !document.isSignedCopy,
                        ocrStatusText = ocrStatusText,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        if (!isSelectionMode) {
            HomeDocumentMenu(
                document = document,
                onAction = onAction,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

private fun ocrStatusLabelRes(status: OcrStatus): Int? = when (status) {
    OcrStatus.NONE -> null
    OcrStatus.PENDING -> R.string.ocr_status_pending
    OcrStatus.PROCESSING -> R.string.ocr_status_running
    OcrStatus.DONE -> null
    OcrStatus.NO_TEXT,
    OcrStatus.FAILED -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentInfoPills(
    organizationLabel: String,
    requiresSignature: Boolean,
    ocrStatusText: String?,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        DocumentInfoPill(
            text = organizationLabel,
            leadingIcon = Icons.Default.Folder
        )
        if (requiresSignature) {
            SignatureStatusPill()
        }
        ocrStatusText?.let { status ->
            DocumentInfoPill(text = status)
        }
    }
}

@Composable
private fun DocumentInfoPill(
    text: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    containerColor: Color = BeamColors.current.documentPillContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color = BeamColors.current.documentPillBorder
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(BeamUi.borderHairline, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.compactPillPaddingVertical),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Spacer(Modifier.width(BeamUi.space4))
            }
            Text(
                text = text,
                style = BeamType.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SignatureStatusPill() {
    val palette = BeamColors.current
    DocumentInfoPill(
        text = stringResource(R.string.pending_signature_status),
        leadingIcon = Icons.Default.Draw,
        containerColor = palette.badgePendingContainer,
        contentColor = palette.badgePendingContent,
        borderColor = palette.badgePendingContent.copy(alpha = 0.24f)
    )
}

@Composable
internal fun HomeDocumentMenu(
    document: DocumentUiModel,
    onAction: (DocumentsAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { showMenu = true }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.cd_document_options),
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
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = BeamUi.space4),
                    thickness = BeamUi.borderHairline,
                    color = BeamSurface.borderSubtle
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.detail_action_move_short)) },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.SingleMoveOpened(document.id))
                },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) }
            )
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
    val palette = BeamColors.current
    Surface(
        color = palette.badgePdfContainer,
        contentColor = palette.badgePdfContent,
        shape = RoundedCornerShape(BeamRadius.xs),
        border = BorderStroke(BeamUi.borderHairline, palette.badgePdfContent.copy(alpha = 0.22f))
    ) {
        Text(
            text = "PDF",
            modifier = Modifier.padding(horizontal = BeamUi.space4, vertical = BeamUi.compactBadgePaddingVertical),
            color = palette.badgePdfContent,
            style = BeamType.caption,
            fontWeight = FontWeight.Bold
        )
    }
}
