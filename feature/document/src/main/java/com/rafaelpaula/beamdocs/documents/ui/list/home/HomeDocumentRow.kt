package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuDivider
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.components.BeamThumbnail
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.components.PremiumContentCard
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.viewer.LocalDocumentSharedTransition
import com.rafaelpaula.beamdocs.documents.ui.viewer.documentSharedThumbnail

@Composable
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
internal fun HomeDocumentCard(
    document: DocumentUiModel,
    thumbnailSize: Dp = BeamUi.documentCardThumbnailSize,
    verticalPadding: Dp = BeamUi.documentCardVerticalPadding,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    reminder: DocumentReminderUiModel? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onMenuExpandedChange: (Boolean) -> Unit = {},
    onPressStart: () -> Unit = {},
    onRequestThumbnail: (Long, String?) -> Unit = { _, _ -> }
) {
    LaunchedEffect(document.id, document.thumbnailRef, document.thumbnailUri) {
        onRequestThumbnail(document.id, document.thumbnailRef)
    }
    PremiumContentCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = documentCardOuterMinHeight(thumbnailSize, verticalPadding)),
        selected = isSelected
    ) {
        HomeDocumentRow(
            document = document,
            thumbnailSize = thumbnailSize,
            verticalPadding = verticalPadding,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            reminder = reminder,
            onClick = onClick,
            onLongClick = onLongClick,
            onAction = onAction,
            onMenuExpandedChange = onMenuExpandedChange,
            onPressStart = onPressStart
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
    reminder: DocumentReminderUiModel? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onMenuExpandedChange: (Boolean) -> Unit = {},
    onPressStart: () -> Unit = {}
) {
    val sharedTransition = LocalDocumentSharedTransition.current
    val thumbnailModifier = sharedTransition?.let { context ->
        val key = context.sourceKeyFor(document.id)
        with(context.transitionScope) {
            documentSharedThumbnail(
                modifier = Modifier,
                key = key,
                animatedVisibilityScope = context.visibilityScope,
                enabled = context.activeKey() == key,
                onSourceBoundsChanged = context.onSourceThumbnailBoundsChanged
            )
        }
    } ?: Modifier
    val policy = BeamUi.adaptivePolicyFor(
        width = androidx.compose.ui.unit.Dp.Unspecified,
        fontScale = LocalDensity.current.fontScale
    )
    val textGroupSpacing = if (policy.useLargeTextRows) BeamUi.space8 else BeamUi.space6
    val stableThumbnailSize = stableDocumentThumbnailSize(thumbnailSize)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (policy.useLargeTextRows) BeamUi.largeTextRowMinHeight else BeamUi.documentRowMinHeight)
            .semantics {
                selected = isSelected
            }
            .pointerInput(document.id, isSelectionMode) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (!isSelectionMode) {
                        onPressStart()
                    }
                }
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
                        modifier = thumbnailModifier,
                        hasSignature = document.isSignedCopy
                    )
                    DocumentThumbnailStatusIndicators(
                        ocrStatus = document.ocrStatus
                    )
                    reminder?.let {
                        ReminderThumbnailIndicator(
                            reminder = it,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }
                    if (document.isFavorite) {
                        FavoriteThumbnailIndicator(
                            modifier = Modifier.align(Alignment.BottomEnd)
                        )
                    }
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
                                imageVector = BeamIcons.Check,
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
                    DocumentDateAndPageRow(
                        formattedDate = document.formattedDate,
                        pageCount = document.pageCount,
                        allowDateWrap = policy.useLargeTextRows
                    )
                    DocumentMetadataIndicators(
                        folderName = document.folderName ?: stringResource(R.string.unfiled_documents),
                        isUnfiled = document.folderId == null,
                        unfiledNeedsAttention = document.isUnfiledAttentionState(),
                        reminder = reminder,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                DocumentTrailingSlot(
                    document = document,
                    selectionActive = isSelectionMode,
                    onAction = onAction,
                    onMenuExpandedChange = onMenuExpandedChange
                )
            }
        }
    }
}

internal fun stableDocumentThumbnailSize(thumbnailSize: Dp): Dp =
    thumbnailSize.coerceIn(
        minimumValue = BeamUi.documentThumbnailMinSize,
        maximumValue = BeamUi.documentThumbnailMaxSize
    )

internal fun documentCardOuterMinHeight(
    thumbnailSize: Dp,
    verticalPadding: Dp
): Dp {
    val visualHeight = stableDocumentThumbnailSize(thumbnailSize) + verticalPadding + verticalPadding
    return maxOf(BeamUi.documentCardOuterMinHeight, visualHeight)
}

/**
 * A card always owns one 48 dp menu slot. Selection only changes its
 * visibility and accessibility, never the title's available width.
 */
@Composable
private fun DocumentTrailingSlot(
    document: DocumentUiModel,
    selectionActive: Boolean,
    onAction: (DocumentsAction) -> Unit,
    onMenuExpandedChange: (Boolean) -> Unit
) {
    val actionVisible = !selectionActive
    Box(
        modifier = Modifier.size(BeamUi.minTouchTarget),
        contentAlignment = Alignment.Center
    ) {
        HomeDocumentMenu(
            document = document,
            onAction = onAction,
            onExpandedChange = onMenuExpandedChange,
            enabled = actionVisible,
            modifier = Modifier
                .alpha(if (actionVisible) 1f else 0f)
                .semantics {
                    if (!actionVisible) hideFromAccessibility()
                }
        )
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
    isUnfiled: Boolean,
    unfiledNeedsAttention: Boolean,
    reminder: DocumentReminderUiModel?,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        DocumentFolderInfoPill(
            folderName = folderName,
            isUnfiledAttention = isUnfiled && unfiledNeedsAttention
        )
        reminder?.let {
            DocumentReminderInlineIndicator(reminder = it)
        }
    }
}

@Composable
private fun BoxScope.DocumentThumbnailStatusIndicators(
    ocrStatus: OcrStatus,
    modifier: Modifier = Modifier
) {
    val ocrLabelRes = ocrThumbnailStatusLabelRes(ocrStatus)
    if (ocrLabelRes != null) {
        val palette = BeamColors.current
        val (icon, containerColor, contentColor) = when (ocrStatus) {
            OcrStatus.PENDING,
            OcrStatus.PROCESSING -> Triple(
                BeamIcons.Processing,
                palette.badgeProcessingContainer,
                palette.badgeProcessingContent
            )
            OcrStatus.FAILED -> Triple(
                BeamIcons.Error,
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
}

@Composable
private fun FavoriteThumbnailIndicator(
    modifier: Modifier = Modifier
) {
    val favoriteDescription = stringResource(R.string.favorites)
    val palette = BeamColors.current
    Icon(
        imageVector = BeamIcons.FavoriteFilled,
        contentDescription = null,
        tint = palette.badgeFavoriteContent,
        modifier = modifier
            .padding(5.dp)
            .size(16.dp)
            .semantics {
                contentDescription = favoriteDescription
            }
    )
}

@Composable
private fun ReminderThumbnailIndicator(
    reminder: DocumentReminderUiModel,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val reminderDescription = "${stringResource(R.string.reminders_screen_title)} ${reminder.formattedDueDate}"
    DocumentThumbnailCornerIcon(
        icon = BeamIcons.Reminder,
        contentDescription = reminderDescription,
        containerColor = when (reminder.status) {
            ReminderStatus.OVERDUE -> palette.overdueContainer
            else -> palette.badgeDeadlineContainer
        },
        contentColor = when (reminder.status) {
            ReminderStatus.OVERDUE -> palette.overdueContent
            else -> palette.badgeDeadlineContent
        },
        borderColor = when (reminder.status) {
            ReminderStatus.OVERDUE -> palette.overdueBorder
            else -> palette.borderSoft.copy(alpha = if (palette.isDark) 0.60f else 0.72f)
        },
        modifier = modifier
    )
}

@Composable
private fun DocumentDateAndPageRow(
    formattedDate: String,
    pageCount: Int,
    allowDateWrap: Boolean,
    modifier: Modifier = Modifier
) {
    val pageCountDescription = pluralStringResource(R.plurals.cd_page_count, pageCount, pageCount)
    val metadataColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.document_added_date, formattedDate),
            style = BeamType.cardMeta,
            color = metadataColor,
            maxLines = if (allowDateWrap) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = " \u00B7 ",
            style = BeamType.cardMeta,
            color = metadataColor
        )
        Row(
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = pageCountDescription
            },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.PagesStack,
                contentDescription = null,
                tint = metadataColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(BeamUi.space4))
            Text(
                text = pageCount.toString(),
                style = BeamType.cardMeta,
                color = metadataColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
    }
}

@Composable
private fun DocumentFolderInfoPill(
    folderName: String,
    isUnfiledAttention: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    DocumentMetadataPill(
        text = folderName,
        leadingIcon = BeamIcons.Folder,
        containerColor = if (isUnfiledAttention) palette.warningCont else palette.folderChipContainer,
        contentColor = if (isUnfiledAttention) palette.warning else palette.folderChipContent,
        borderColor = if (isUnfiledAttention) {
            palette.warning.copy(alpha = if (palette.isDark) 0.48f else 0.36f)
        } else {
            palette.documentPillBorder
        },
        modifier = modifier
    )
}

internal fun DocumentUiModel.isUnfiledAttentionState(
    nowMillis: Long = System.currentTimeMillis()
): Boolean =
    folderId == null &&
        createdAtMillis > 0L &&
        nowMillis - createdAtMillis >= UNFILED_ATTENTION_THRESHOLD_MILLIS

private const val UNFILED_ATTENTION_THRESHOLD_DAYS = 3L
private const val UNFILED_ATTENTION_THRESHOLD_MILLIS =
    UNFILED_ATTENTION_THRESHOLD_DAYS * 24L * 60L * 60L * 1000L

@Composable
private fun DocumentReminderInlineIndicator(
    reminder: DocumentReminderUiModel,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val reminderDescription = "${stringResource(R.string.reminders_screen_title)} ${reminder.formattedDueDate}"
    val contentColor = when (reminder.status) {
        ReminderStatus.OVERDUE -> palette.overdueContent
        ReminderStatus.TODAY,
        ReminderStatus.TOMORROW,
        ReminderStatus.UPCOMING -> palette.warning
        ReminderStatus.LATER -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = modifier
            .heightIn(min = BeamUi.documentMetadataItemMinHeight)
            .semantics {
                contentDescription = reminderDescription
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = BeamIcons.Reminder,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(BeamUi.documentChipIcon)
        )
        Spacer(Modifier.width(BeamUi.space4))
        Text(
            text = reminder.formattedDueDate,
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
    borderColor: Color? = null,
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
            borderColor ?: palette.borderSoft.copy(alpha = if (palette.isDark) 0.60f else 0.72f)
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
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled) showMenu = false
    }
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
                    enabled = enabled,
                    role = Role.Button,
                    onClick = { showMenu = true }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = BeamIcons.MoreVertical,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(BeamUi.documentTrailingActionIconSize)
            )
        }
        BeamDropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            offset = DpOffset(x = 0.dp, y = BeamUi.space24)
        ) {
            if (!document.isSignedCopy) {
                BeamMenuRow(
                    icon = BeamIcons.Signature,
                    label = stringResource(R.string.action_sign_now),
                    onClick = {
                        showMenu = false
                        onAction(DocumentsAction.SignNow(document.id))
                    }
                )
            }
            BeamMenuRow(
                icon = BeamIcons.Reminder,
                label = stringResource(R.string.post_scan_action_add_reminder),
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.AddReminderClick(document.id))
                }
            )
            BeamMenuRow(
                icon = BeamIcons.Folder,
                label = stringResource(R.string.detail_action_move_short),
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.SingleMoveOpened(document.id))
                }
            )
            BeamMenuRow(
                icon = if (document.isFavorite) BeamIcons.Favorite else BeamIcons.Favorite,
                label = stringResource(
                    if (document.isFavorite) {
                        R.string.action_remove_from_favorites
                    } else {
                        R.string.action_add_to_favorites
                    }
                ),
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.ToggleFavorite(document.id, !document.isFavorite))
                }
            )
            BeamMenuRow(
                icon = BeamIcons.Share,
                label = stringResource(R.string.action_share),
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.ShareClick(document))
                }
            )
            BeamMenuDivider()
            BeamMenuRow(
                icon = BeamIcons.Delete,
                label = stringResource(R.string.action_delete),
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.DeleteClick(document.id))
                },
                isDestructive = true
            )
        }
    }
}
