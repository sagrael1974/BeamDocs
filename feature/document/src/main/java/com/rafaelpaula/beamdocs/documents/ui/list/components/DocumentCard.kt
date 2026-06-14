package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamThumbnail
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DocumentCard(
    document: DocumentUiModel,
    isPro: Boolean,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val policy = BeamUi.adaptivePolicyFor(
        width = androidx.compose.ui.unit.Dp.Unspecified,
        fontScale = LocalDensity.current.fontScale
    )
    val rowSpacing = if (policy.useLargeTextRows) BeamUi.documentRowLargeTextSpacing else BeamUi.space4
    val backgroundColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        BeamSurface.surfaceRaised
    }

    val borderColor = if (isSelected) {
        palette.outlineStrong
    } else {
        BeamSurface.borderSubtle
    }
    val selectionState = stringResource(
        if (isSelected) R.string.cd_document_selected else R.string.cd_document_not_selected
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BeamRadius.md))
            .semantics {
                selected = isSelected
                stateDescription = selectionState
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(BeamRadius.lg),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(
            if (isSelected) BeamUi.documentCardSelectedBorderWidth else BeamUi.borderThin,
            borderColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (policy.useLargeTextRows) BeamUi.largeTextRowMinHeight else BeamUi.documentRowMinHeight)
                .padding(BeamUi.space12)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = if (isSelectionMode) 0.dp else BeamUi.minTouchTarget)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        BeamThumbnail(
                            thumbnailUri = document.thumbnailUri,
                            size = BeamUi.thumbnailCompact,
                            hasSignature = document.isSignedCopy
                        )
                        if (isSelected) {
                            Surface(
                                modifier = Modifier.padding(BeamUi.space4).size(BeamUi.iconMd),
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
                        if (document.requiresSignature && !document.isSignedCopy && !isSelected) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(BeamUi.space4)
                                    .size(BeamUi.iconMd),
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = CircleShape,
                                border = BorderStroke(BeamUi.documentCardSelectedBorderWidth, MaterialTheme.colorScheme.surface)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Draw,
                                    contentDescription = null,
                                    modifier = Modifier.padding(BeamUi.documentStatusChipPaddingVertical),
                                    tint = MaterialTheme.colorScheme.onErrorContainer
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
                            DocumentPdfBadge()
                            Spacer(Modifier.width(BeamUi.space8))
                            Text(
                                text = document.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = if (policy.useLargeTextRows) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = listOfNotNull(
                                document.formattedDate,
                                pluralStringResource(
                                    R.plurals.page_count,
                                    document.pageCount,
                                    document.pageCount
                                )
                            ).joinToString(" - "),
                            style = BeamType.cardMeta,
                            maxLines = if (policy.useLargeTextRows) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        DocumentCardStatusRow(
                            document = document,
                            isPro = isPro,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            if (!isSelectionMode) {
                var showMenu by remember { mutableStateOf(false) }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.cd_document_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (!document.isSignedCopy) {
                            if (document.requiresSignature) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_sign_now)) },
                                    onClick = {
                                        showMenu = false
                                        onAction(DocumentsAction.SignNow(document.id))
                                    },
                                    leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_remove_to_sign)) },
                                    onClick = {
                                        showMenu = false
                                        onAction(DocumentsAction.RemoveRequiresSignature(document.id))
                                    },
                                    leadingIcon = { Icon(Icons.Default.EditOff, contentDescription = null) }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_sign_now)) },
                                    onClick = {
                                        showMenu = false
                                        onAction(DocumentsAction.SignNow(document.id))
                                    },
                                    leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_mark_to_sign)) },
                                    onClick = {
                                        showMenu = false
                                        onAction(DocumentsAction.MarkRequiresSignature(document.id))
                                    },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = BeamUi.space4),
                                thickness = BeamUi.borderHairline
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
                                onShareClick()
                            },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_delete)) },
                            onClick = {
                                showMenu = false
                                onDeleteClick()
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentCardStatusRow(
    document: DocumentUiModel,
    isPro: Boolean,
    modifier: Modifier = Modifier
) {
    val chips = buildList {
        val organizationLabel = document.folderName
            ?: document.categoryLabel?.takeIf { isPro }?.let { stringResource(it) }
        organizationLabel?.let { add(StatusChipData(it, StatusChipTone.Neutral, Icons.Default.Folder)) }
        if (document.requiresSignature && !document.isSignedCopy) {
            add(StatusChipData(stringResource(R.string.pending_signature_status), StatusChipTone.Attention))
        } else if (document.isSignedCopy) {
            add(StatusChipData(stringResource(R.string.signed_status), StatusChipTone.Positive))
        }
        when (document.ocrStatus) {
            OcrStatus.PENDING -> add(StatusChipData(stringResource(R.string.ocr_status_pending), StatusChipTone.Primary))
            OcrStatus.PROCESSING -> add(StatusChipData(stringResource(R.string.ocr_status_running), StatusChipTone.Primary))
            OcrStatus.NO_TEXT -> add(StatusChipData(stringResource(R.string.ocr_status_no_text), StatusChipTone.Attention))
            OcrStatus.FAILED -> add(StatusChipData(stringResource(R.string.ocr_status_failed_short), StatusChipTone.Error))
            else -> Unit
        }
    }

    if (chips.isEmpty()) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        chips.forEach { chip ->
            DocumentStatusChip(chip)
        }
    }
}

@Composable
private fun DocumentStatusChip(chip: StatusChipData) {
    val palette = BeamColors.current
    val color = when (chip.tone) {
        StatusChipTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
        StatusChipTone.Primary -> MaterialTheme.colorScheme.primary
        StatusChipTone.Attention -> MaterialTheme.colorScheme.tertiary
        StatusChipTone.Positive -> MaterialTheme.colorScheme.secondary
        StatusChipTone.Error -> MaterialTheme.colorScheme.error
    }

    if (chip.tone == StatusChipTone.Neutral) {
        Surface(
            color = palette.documentPillContainer,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(BeamRadius.pill),
            border = BorderStroke(BeamUi.borderHairline, palette.documentPillBorder)
        ) {
            DocumentStatusChipText(
                label = chip.label,
                leadingIcon = chip.leadingIcon
            )
        }
        return
    }

    Surface(
        color = color.copy(alpha = 0.08f),
        contentColor = color,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(BeamUi.borderHairline, color.copy(alpha = 0.12f))
    ) {
        DocumentStatusChipText(chip.label)
    }
}

@Composable
private fun DocumentStatusChipText(
    label: String,
    leadingIcon: ImageVector? = null
) {
    Row(
        modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.compactPillPaddingVertical),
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
            text = label,
            style = BeamType.caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
private fun DocumentPdfBadge() {
    val palette = BeamColors.current
    Text(
        text = "PDF",
        modifier = Modifier
            .border(
                width = BeamUi.borderThin,
                color = palette.compactBadgeBorder,
                shape = RoundedCornerShape(BeamRadius.xs)
            )
            .padding(horizontal = BeamUi.space4, vertical = BeamUi.compactBadgePaddingVertical),
        color = palette.compactBadgeContent,
        style = BeamType.caption,
        fontWeight = FontWeight.Bold,
        maxLines = 1
    )
}

private data class StatusChipData(
    val label: String,
    val tone: StatusChipTone,
    val leadingIcon: ImageVector? = null
)

private enum class StatusChipTone {
    Neutral,
    Primary,
    Attention,
    Positive,
    Error
}
