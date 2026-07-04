package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamThumbnail
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.shouldShowDocumentOcrBadge
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun HomeDocumentCard(
    document: DocumentUiModel,
    thumbnailSize: Dp = BeamUi.thumbnailCompact,
    verticalPadding: Dp = BeamUi.space12,
    emphasizedSurface: Boolean = false,
    highlightedFolderPill: Boolean = false,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    openQuickActionMenuOnLongClick: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit = { _, _ -> }
) {
    LaunchedEffect(document.id, document.thumbnailRef, document.thumbnailUri) {
        onRequestThumbnail(document.id, document.thumbnailRef)
    }
    val palette = BeamColors.current
    val containerColor = if (emphasizedSurface) {
        if (palette.isDark) palette.surfaceVar else palette.surface
    } else {
        BeamSurface.surfaceRaised
    }
    val borderColor = if (emphasizedSurface) {
        if (palette.isDark) palette.outlineStrong else palette.borderSoft
    } else {
        BeamSurface.borderSubtle
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = containerColor,
        border = BorderStroke(BeamUi.borderThin, borderColor)
    ) {
        HomeDocumentRow(
            document = document,
            thumbnailSize = thumbnailSize,
            verticalPadding = verticalPadding,
            highlightedFolderPill = highlightedFolderPill,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            openQuickActionMenuOnLongClick = openQuickActionMenuOnLongClick,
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
    verticalPadding: Dp = BeamUi.space12,
    highlightedFolderPill: Boolean = false,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    openQuickActionMenuOnLongClick: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit
) {
    val policy = BeamUi.adaptivePolicyFor(
        width = androidx.compose.ui.unit.Dp.Unspecified,
        fontScale = LocalDensity.current.fontScale
    )
    val rowSpacing = if (policy.useLargeTextRows) BeamUi.documentRowLargeTextSpacing else BeamUi.space6
    val ocrStatusText = ocrStatusLabelRes(document.ocrStatus)?.let { stringResource(it) }
    val selectionState = stringResource(
        if (isSelected) R.string.cd_document_selected else R.string.cd_document_not_selected
    )
    var showQuickActionMenu by remember { mutableStateOf(false) }
    val handleLongClick = {
        when (documentLongClickBehavior(openQuickActionMenuOnLongClick, isSelectionMode)) {
            DocumentLongClickBehavior.OpenQuickActionMenu -> showQuickActionMenu = true
            DocumentLongClickBehavior.ToggleSelection -> onLongClick()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (policy.useLargeTextRows) BeamUi.largeTextRowMinHeight else BeamUi.documentRowMinHeight)
            .semantics {
                selected = isSelected
                stateDescription = selectionState
            }
            .combinedClickable(onClick = onClick, onLongClick = handleLongClick)
            .padding(horizontal = BeamUi.space16, vertical = verticalPadding)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = if (isSelectionMode) 0.dp else BeamUi.minTouchTarget * 2f),
                verticalAlignment = Alignment.Top
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    BeamThumbnail(
                        thumbnailUri = document.thumbnailUri,
                        size = thumbnailSize,
                        hasSignature = document.isSignedCopy
                    )
                    if (document.requiresSignature && !document.isSignedCopy) {
                        SignatureStatusThumbnailBadge(
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }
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
                    Text(
                        text = document.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                        ocrStatusText = ocrStatusText,
                        highlightedFolderPill = highlightedFolderPill,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        if (!isSelectionMode) {
            Row(
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                FavoriteStarButton(
                    isFavorite = document.isFavorite,
                    onClick = {
                        onAction(DocumentsAction.ToggleFavorite(document.id, !document.isFavorite))
                    }
                )
                HomeDocumentMenu(
                    document = document,
                    onAction = onAction,
                    expandedFromParent = showQuickActionMenu,
                    onParentExpandedChange = { showQuickActionMenu = it }
                )
            }
        }
    }
}

internal enum class DocumentLongClickBehavior {
    ToggleSelection,
    OpenQuickActionMenu
}

internal fun documentLongClickBehavior(
    openQuickActionMenuOnLongClick: Boolean,
    isSelectionMode: Boolean
): DocumentLongClickBehavior =
    if (openQuickActionMenuOnLongClick && !isSelectionMode) {
        DocumentLongClickBehavior.OpenQuickActionMenu
    } else {
        DocumentLongClickBehavior.ToggleSelection
    }

@Composable
private fun FavoriteStarButton(
    isFavorite: Boolean,
    onClick: () -> Unit
) {
    val scale = remember { Animatable(1f) }
    var hasFavoriteStateSettled by remember { mutableStateOf(false) }
    LaunchedEffect(isFavorite) {
        if (!hasFavoriteStateSettled) {
            hasFavoriteStateSettled = true
            return@LaunchedEffect
        }
        scale.snapTo(1f)
        scale.animateTo(1.15f, animationSpec = spring(stiffness = 700f, dampingRatio = 0.62f))
        scale.animateTo(1f, animationSpec = spring(stiffness = 650f, dampingRatio = 0.78f))
    }
    val label = stringResource(
        if (isFavorite) R.string.cd_remove_from_favorites else R.string.cd_add_to_favorites
    )
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(BeamUi.minTouchTarget)
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
            contentDescription = label,
            tint = if (isFavorite) BeamColors.current.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(BeamUi.iconMd)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
        )
    }
}

private fun ocrStatusLabelRes(status: OcrStatus): Int? = when (status) {
    OcrStatus.NONE -> null
    OcrStatus.PENDING -> R.string.ocr_status_pending
    OcrStatus.PROCESSING -> R.string.ocr_status_running
    OcrStatus.DONE -> null
    OcrStatus.NO_TEXT -> null
    OcrStatus.FAILED -> R.string.ocr_status_failed_short
}.takeIf { status.shouldShowDocumentOcrBadge }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentInfoPills(
    organizationLabel: String,
    ocrStatusText: String?,
    highlightedFolderPill: Boolean,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        DocumentInfoPill(
            text = organizationLabel,
            leadingIcon = Icons.Default.Folder,
            highlighted = highlightedFolderPill
        )
        ocrStatusText?.let { status ->
            DocumentInfoPill(text = status)
        }
    }
}

@Composable
private fun DocumentInfoPill(
    text: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    highlighted: Boolean = false,
    containerColor: Color = BeamColors.current.documentPillContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color = BeamColors.current.documentPillBorder
) {
    val palette = BeamColors.current
    val resolvedContentColor = when {
        highlighted && palette.isDark -> palette.primary
        highlighted -> palette.primaryPressed
        else -> contentColor
    }
    val resolvedContainerColor = if (highlighted) {
        resolvedContentColor.copy(alpha = if (palette.isDark) 0.14f else 0.08f)
    } else {
        containerColor
    }
    val resolvedBorderColor = if (highlighted) {
        resolvedContentColor.copy(alpha = if (palette.isDark) 0.55f else 0.42f)
    } else {
        borderColor
    }
    Surface(
        color = resolvedContainerColor,
        contentColor = resolvedContentColor,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = if (highlighted) null else BorderStroke(BeamUi.borderHairline, resolvedBorderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.compactPillPaddingVertical),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = resolvedContentColor,
                    modifier = Modifier.size(BeamUi.documentChipIcon)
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
private fun SignatureStatusThumbnailBadge(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier
            .padding(BeamUi.space4)
            .size(BeamUi.iconMd),
        color = palette.badgePendingContainer,
        contentColor = palette.badgePendingContent,
        shape = CircleShape,
        border = BorderStroke(BeamUi.borderThin, palette.badgePendingContent.copy(alpha = 0.24f))
    ) {
        Icon(
            imageVector = Icons.Default.Draw,
            contentDescription = stringResource(R.string.pending_signature_status),
            modifier = Modifier.padding(BeamUi.space4 / 2),
            tint = palette.badgePendingContent
        )
    }
}

@Composable
internal fun HomeDocumentMenu(
    document: DocumentUiModel,
    onAction: (DocumentsAction) -> Unit,
    modifier: Modifier = Modifier,
    expandedFromParent: Boolean = false,
    onParentExpandedChange: (Boolean) -> Unit = {},
    showButton: Boolean = true
) {
    var showMenu by remember { mutableStateOf(false) }
    val menuExpanded = showMenu || expandedFromParent
    fun dismissMenu() {
        showMenu = false
        onParentExpandedChange(false)
    }
    Box(modifier = modifier) {
        if (showButton) {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.cd_document_options),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Box(modifier = Modifier.size(BeamUi.space4))
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { dismissMenu() },
            containerColor = BeamSurface.surfaceFloating
        ) {
            if (!document.isSignedCopy) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_sign_now)) },
                    onClick = {
                        dismissMenu()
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
                        dismissMenu()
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
                    dismissMenu()
                    onAction(DocumentsAction.SingleMoveOpened(document.id))
                },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                onClick = {
                    dismissMenu()
                    onAction(DocumentsAction.ShareClick(document))
                },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete)) },
                onClick = {
                    dismissMenu()
                    onAction(DocumentsAction.DeleteClick(document.id))
                },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
            )
        }
    }
}
