package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamThumbnail
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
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
    thumbnailSize: Dp = BeamUi.documentCardThumbnailSize,
    verticalPadding: Dp = BeamUi.documentCardVerticalPadding,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    hasReminder: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onMenuExpandedChange: (Boolean) -> Unit = {},
    onRequestThumbnail: (Long, String?) -> Unit = { _, _ -> }
) {
    LaunchedEffect(document.id, document.thumbnailRef, document.thumbnailUri) {
        onRequestThumbnail(document.id, document.thumbnailRef)
    }
    val palette = BeamColors.current
    val containerColor = if (palette.isDark) palette.surfaceRaised else palette.surfaceVar
    val shadowElevation = BeamUi.documentCardShadowElevation
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        tonalElevation = BeamElevation.none,
        shadowElevation = shadowElevation
    ) {
        HomeDocumentRow(
            document = document,
            thumbnailSize = thumbnailSize,
            verticalPadding = verticalPadding,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            hasReminder = hasReminder,
            onClick = onClick,
            onLongClick = onLongClick,
            onAction = onAction,
            onMenuExpandedChange = onMenuExpandedChange
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun HomeDocumentRow(
    document: DocumentUiModel,
    thumbnailSize: Dp = BeamUi.documentCardThumbnailSize,
    verticalPadding: Dp = BeamUi.documentCardVerticalPadding,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    hasReminder: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onMenuExpandedChange: (Boolean) -> Unit = {}
) {
    val policy = BeamUi.adaptivePolicyFor(
        width = androidx.compose.ui.unit.Dp.Unspecified,
        fontScale = LocalDensity.current.fontScale
    )
    val textGroupSpacing = if (policy.useLargeTextRows) BeamUi.space8 else BeamUi.space4
    val stableThumbnailSize = thumbnailSize.coerceIn(
        minimumValue = BeamUi.documentThumbnailMinSize,
        maximumValue = BeamUi.documentThumbnailMaxSize
    )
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
            .padding(horizontal = BeamUi.space16, vertical = verticalPadding)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    BeamThumbnail(
                        thumbnailUri = document.thumbnailUri,
                        size = stableThumbnailSize,
                        hasSignature = document.isSignedCopy
                    )
                    DocumentThumbnailStatusIndicators(
                        ocrStatus = document.ocrStatus,
                        hasReminder = hasReminder
                    )
                    if (isSelected) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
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
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = stableThumbnailSize),
                    verticalArrangement = Arrangement.spacedBy(
                        space = textGroupSpacing,
                        alignment = Alignment.CenterVertically
                    )
                ) {
                    Text(
                        text = document.listTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.document_added_date, document.formattedDate),
                        style = BeamType.cardMeta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (policy.useLargeTextRows) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    DocumentMetadataIndicators(
                        folderName = document.folderName ?: stringResource(R.string.unfiled_documents),
                        pageCount = document.pageCount,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!isSelectionMode) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterVertically),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (document.isFavorite) {
                            FavoriteIndicator()
                        }
                        HomeDocumentMenu(
                            document = document,
                            onAction = onAction,
                            onExpandedChange = onMenuExpandedChange
                        )
                    }
                }
            }
        }
    }
}

private fun ocrThumbnailStatusLabelRes(status: OcrStatus): Int? = when (status) {
    OcrStatus.NONE -> null
    OcrStatus.PENDING -> R.string.ocr_status_running
    OcrStatus.PROCESSING -> R.string.ocr_status_running
    OcrStatus.DONE -> null
    OcrStatus.NO_TEXT -> null
    OcrStatus.FAILED -> R.string.ocr_status_failed
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentMetadataIndicators(
    folderName: String,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        DocumentFolderInfoPill(folderName = folderName)
        DocumentPageCountIndicator(pageCount = pageCount)
    }
}

@Composable
private fun BoxScope.DocumentThumbnailStatusIndicators(
    ocrStatus: OcrStatus,
    hasReminder: Boolean,
    modifier: Modifier = Modifier
) {
    val ocrLabelRes = ocrThumbnailStatusLabelRes(ocrStatus)
    if (ocrLabelRes != null) {
        val palette = BeamColors.current
        val (icon, containerColor, contentColor) = when (ocrStatus) {
            OcrStatus.PENDING,
            OcrStatus.PROCESSING -> Triple(
                Icons.Default.Sync,
                palette.badgeProcessingContainer,
                palette.badgeProcessingContent
            )
            OcrStatus.FAILED -> Triple(
                Icons.Default.Error,
                palette.badgeErrorContainer,
                palette.badgeErrorContent
            )
            OcrStatus.NONE,
            OcrStatus.DONE,
            OcrStatus.NO_TEXT -> return
        }
        DocumentThumbnailCornerIcon(
            icon = icon,
            contentDescription = stringResource(ocrLabelRes),
            containerColor = containerColor,
            contentColor = contentColor,
            modifier = modifier.align(Alignment.TopStart)
        )
    }
    if (hasReminder) {
        val palette = BeamColors.current
        DocumentThumbnailCornerIcon(
            icon = Icons.Default.Event,
            contentDescription = stringResource(R.string.reminders_screen_title),
            containerColor = palette.badgeDeadlineContainer,
            contentColor = palette.badgeDeadlineContent,
            modifier = modifier.align(Alignment.TopEnd)
        )
    }
}

@Composable
private fun FavoriteIndicator(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val favoriteDescription = stringResource(R.string.favorites)
    Box(
        modifier = modifier
            .size(BeamUi.minTouchTarget)
            .semantics {
                contentDescription = favoriteDescription
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = palette.favorite,
            modifier = Modifier.size(BeamUi.documentTrailingActionIconSize)
        )
    }
}

@Composable
private fun DocumentFolderInfoPill(
    folderName: String,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    DocumentMetadataPill(
        text = folderName,
        leadingIcon = Icons.Default.Folder,
        contentColor = palette.textMuted,
        modifier = modifier
    )
}

@Composable
private fun DocumentPageCountIndicator(
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    val label = pluralStringResource(R.plurals.cd_page_count, pageCount, pageCount)
    DocumentMetadataInlineIndicator(
        text = pluralStringResource(R.plurals.page_count, pageCount, pageCount),
        contentDescription = label,
        modifier = modifier
    )
}

@Composable
private fun DocumentMetadataInlineIndicator(
    text: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(
        modifier = modifier
            .heightIn(min = BeamUi.documentMetadataItemMinHeight)
            .semantics {
                this.contentDescription = contentDescription
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = BeamType.caption,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
private fun DocumentThumbnailCornerIcon(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier
            .padding(BeamUi.space4)
            .size(BeamUi.iconLg)
            .semantics {
                this.contentDescription = contentDescription
            },
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(
            BeamUi.borderHairline,
            palette.borderSoft.copy(alpha = if (palette.isDark) 0.60f else 0.72f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm),
                tint = contentColor
            )
        }
    }
}

@Composable
private fun DocumentMetadataPill(
    text: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    containerColor: Color = BeamColors.current.documentPillContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color? = BeamColors.current.documentPillBorder
) {
    val resolvedContentColor = contentColor
    val resolvedContainerColor = containerColor
    val resolvedBorderColor = borderColor
    Surface(
        modifier = modifier.heightIn(min = BeamUi.documentMetadataItemMinHeight),
        color = resolvedContainerColor,
        contentColor = resolvedContentColor,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = resolvedBorderColor?.let { BorderStroke(BeamUi.borderHairline, it) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.compactPillPaddingVertical),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = resolvedContentColor,
                modifier = Modifier.size(BeamUi.documentChipIcon)
            )
            Spacer(Modifier.width(BeamUi.space4))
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
internal fun HomeDocumentMenu(
    document: DocumentUiModel,
    onAction: (DocumentsAction) -> Unit,
    onExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    LaunchedEffect(showMenu) {
        onExpandedChange(showMenu)
    }
    DisposableEffect(Unit) {
        onDispose {
            onExpandedChange(false)
        }
    }
    val menuDescription = stringResource(R.string.cd_document_options)
    Box(modifier = modifier.size(BeamUi.minTouchTarget)) {
        Box(
            modifier = Modifier
                .size(BeamUi.minTouchTarget)
                .semantics {
                    contentDescription = menuDescription
                }
                .clickable(
                    role = Role.Button,
                    onClick = { showMenu = true }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(BeamUi.documentTrailingActionIconSize)
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            offset = DpOffset(x = 0.dp, y = BeamUi.space24),
            shape = RoundedCornerShape(BeamRadius.lg),
            containerColor = BeamSurface.surfaceFloating,
            tonalElevation = BeamElevation.none,
            shadowElevation = BeamElevation.modal,
            border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle.copy(alpha = 0.55f))
        ) {
            if (!document.isSignedCopy) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_sign_now)) },
                    onClick = {
                        showMenu = false
                        onAction(DocumentsAction.SignNow(document.id))
                    },
                    leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.post_scan_action_add_reminder)) },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.AddReminderClick(document.id))
                },
                leadingIcon = { Icon(Icons.Default.Event, contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.detail_action_move_short)) },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.SingleMoveOpened(document.id))
                },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (document.isFavorite) {
                                R.string.action_remove_from_favorites
                            } else {
                                R.string.action_add_to_favorites
                            }
                        )
                    )
                },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.ToggleFavorite(document.id, !document.isFavorite))
                },
                leadingIcon = {
                    Icon(
                        if (document.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = null
                    )
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.ShareClick(document))
                },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = BeamUi.space4),
                thickness = BeamUi.borderHairline,
                color = BeamSurface.borderSubtle
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete)) },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.DeleteClick(document.id))
                },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                colors = MenuDefaults.itemColors(
                    textColor = BeamColors.current.danger,
                    leadingIconColor = BeamColors.current.danger
                )
            )
        }
    }
}

@Composable
internal fun BoxScope.DocumentMenuScrim(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (visible) {
        Box(
            modifier = modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.40f))
        )
    }
}
