package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemKind
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderRootMetaKind
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderRootMetaKind

private const val FolderRowOptionsVisibleAlpha = 0.25f

@Composable
internal fun FolderHubRow(
    state: FolderHubRowState,
    actions: FolderHubRowActions
) {
    val palette = BeamColors.current
    val isCustomFolder = state.item.kind == FolderHubItemKind.CUSTOM_FOLDER
    val isLastInGroup = state.groupPosition == FolderGroupPosition.LAST ||
        state.groupPosition == FolderGroupPosition.SINGLE
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .folderGroupSurface(state.groupPosition)
    ) {
        FolderHubSwipeRevealRow(
            enabled = isCustomFolder && !state.selectionMode,
            isOpen = state.swipeOpen,
            onOpenChange = actions.onSwipeOpenChange,
            onOptionsClick = actions.onOptionsClick,
            modifier = Modifier.fillMaxWidth()
        ) { revealProgress, closeReveal, revealOpen ->
            FolderHubItemSurface(
                state = state,
                revealProgress = revealProgress,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (revealOpen) {
                        closeReveal()
                    } else {
                        actions.onClick()
                    }
                },
                onLongClick = actions.onLongClick,
                onOptionsClick = actions.onOptionsClick
            )
        }
        if (!isLastInGroup) {
            HorizontalDivider(
                modifier = Modifier.padding(
                    start = BeamUi.space20 + BeamUi.folderRowIconContainer + BeamUi.space8
                ),
                color = palette.divider
            )
        }
    }
}

@Composable
private fun FolderSelectionIndicator(
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val containerColor by animateColorAsState(
        targetValue = if (selected) palette.primary else Color.Transparent,
        animationSpec = BeamMotion.fast(),
        label = "folder_selection_indicator_container"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.borderSoft,
        animationSpec = BeamMotion.fast(),
        label = "folder_selection_indicator_border"
    )
    Surface(
        modifier = modifier.size(24.dp),
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(BeamUi.borderHairline, borderColor)
    ) {
        if (selected) {
            Icon(
                imageVector = BeamIcons.Check,
                contentDescription = null,
                modifier = Modifier
                    .padding(BeamUi.space4)
                    .clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun rememberFolderRowSurfaceState(
    isPressed: Boolean,
    isHovered: Boolean,
    isFocused: Boolean,
    isSelected: Boolean,
    isHighlighted: Boolean = false,
    containerLabel: String,
    borderLabel: String,
    scaleLabel: String
): FolderRowSurfaceState {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val restingContainer = Color.Transparent
    val hoveredContainer = palette.surfaceMuted
    val containerColor by animateColorAsState(
        targetValue = when {
            isPressed -> stateLayer.pressedContainer
            isSelected -> stateLayer.selectedContainer
            isHighlighted -> stateLayer.selectedContainer
            isFocused -> stateLayer.selectedContainer
            isHovered -> hoveredContainer
            else -> restingContainer
        },
        animationSpec = BeamMotion.fast(),
        label = containerLabel
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> stateLayer.focusedBorder
            isSelected -> stateLayer.selectedBorder
            isHighlighted -> stateLayer.selectedBorder
            else -> Color.Transparent
        },
        animationSpec = BeamMotion.fast(),
        label = borderLabel
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.992f else 1f,
        animationSpec = BeamMotion.springCritical(),
        label = scaleLabel
    )
    return FolderRowSurfaceState(
        containerColor = containerColor,
        borderColor = borderColor,
        scale = scale
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderHubItemSurface(
    state: FolderHubRowState,
    revealProgress: Float,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOptionsClick: () -> Unit
) {
    val item = state.item
    val isSystemFolder = item.kind == FolderHubItemKind.SYSTEM_UNFILED
    val isPinned = item.isPinned && !isSystemFolder
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val surfaceState = rememberFolderRowSurfaceState(
        isPressed = isPressed,
        isHovered = isHovered,
        isFocused = isFocused,
        isSelected = state.selected,
        isHighlighted = state.highlighted,
        containerLabel = "folder_hub_row_container",
        borderLabel = "folder_hub_row_border",
        scaleLabel = "folder_hub_row_scale"
    )
    val documentCountLabel = pluralStringResource(
        R.plurals.folder_document_count,
        item.documentCount,
        item.documentCount
    )
    val metaLabel = folderMetaLabel(
        item = item,
        documentCountLabel = documentCountLabel
    )
    val pinnedLabel = stringResource(R.string.folder_pinned)
    val cardDescription = buildString {
        append(item.name)
        append(". ")
        append(metaLabel)
        if (state.selected) {
            append(". ")
            append(stringResource(R.string.cd_document_selected))
        }
        if (isPinned) {
            append(". ")
            append(pinnedLabel)
        }
    }
    Box(
        modifier = modifier
            .scale(surfaceState.scale)
            .hoverable(interactionSource = interactionSource)
            .focusable(interactionSource = interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = cardDescription
            }
            .background(surfaceState.containerColor, RectangleShape)
            .border(
                width = BeamUi.borderHairline,
                color = surfaceState.borderColor,
                shape = RectangleShape
            )
    ) {
        FolderHubRowContent(
            state = FolderHubRowContentState(
                item = item,
                isSystemFolder = isSystemFolder,
                isPinned = isPinned,
                showPinnedIndicator = state.showPinnedIndicator,
                metaLabel = metaLabel,
                selected = state.selected,
                revealProgress = revealProgress,
                optionsAlpha = (1f - revealProgress * 1.8f).coerceIn(0f, 1f)
            ),
            onOptionsClick = onOptionsClick
        )
    }
}

@Composable
private fun folderMetaLabel(
    item: FolderHubItemUiModel,
    documentCountLabel: String
): String {
    return when (folderRootMetaKind(item.documentCount)) {
        FolderRootMetaKind.DOCUMENT_COUNT -> documentCountLabel
        FolderRootMetaKind.EMPTY -> stringResource(R.string.folder_empty_root_meta)
    }
}

@Composable
private fun FolderHubRowContent(
    state: FolderHubRowContentState,
    onOptionsClick: () -> Unit
) {
    val trailingRevealReserve = if (state.isSystemFolder) {
        0.dp
    } else {
        BeamUi.folderRevealWidth * state.revealProgress
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.folderHubRowMinHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = BeamUi.space20,
                    top = BeamUi.space8,
                    end = BeamUi.space20 + trailingRevealReserve,
                    bottom = BeamUi.space8
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderHubFolderIcon(
                isSystemFolder = state.isSystemFolder,
                modifier = Modifier.clearAndSetSemantics {}
            )
            Spacer(Modifier.width(BeamUi.space8))
            FolderHubRowLabels(
                state = state,
                modifier = Modifier.weight(1f)
            )
            if (!state.isSystemFolder) {
                Spacer(Modifier.width(BeamUi.space4))
                FolderHubRowTrailingAction(
                    selected = state.selected,
                    optionsAlpha = state.optionsAlpha,
                    onOptionsClick = onOptionsClick
                )
            }
        }
    }
}

/** Name, inbox label and meta line of a folder row. */
@Composable
private fun FolderHubRowLabels(
    state: FolderHubRowContentState,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val folderAccentContent = palette.iconSecondary
    // Opaque token, never alpha over `onSurfaceVariant`: that pushed the meta line
    // below 4.5:1. Only counted folders reach this colour — see the subtitle below.
    val folderMetaColor = palette.textSub
    Column(modifier = modifier) {
        if (state.isSystemFolder) {
            Text(
                text = stringResource(R.string.folders_inbox_label),
                style = BeamType.caption,
                fontWeight = FontWeight.Bold,
                color = folderAccentContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(BeamUi.space4))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = state.item.name,
                style = BeamType.cardTitle,
                fontWeight = FontWeight.SemiBold,
                color = if (state.isSystemFolder) {
                    folderAccentContent
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (state.isPinned && state.showPinnedIndicator) {
                Spacer(Modifier.width(BeamUi.space8))
                FolderPinnedIndicator(
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
        }
        // An empty folder shows no meta line: `Leer` / `Pusty` repeated down the
        // list carries no information at list scale. The state stays available
        // non-visually through the row's content description, which still spells
        // out `metaLabel`.
        val subtitle = when {
            state.isSystemFolder -> stringResource(R.string.folders_unfiled_subtitle)
            state.item.documentCount > 0 -> state.metaLabel
            else -> null
        }
        if (subtitle != null) {
            Spacer(Modifier.height(BeamUi.space8))
            Text(
                text = subtitle,
                style = BeamType.cardMeta,
                color = if (state.isSystemFolder) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    folderMetaColor
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Trailing slot of a folder row: the selection tick while selecting, otherwise
 * the options button, which fades out as the swipe reveal takes its place.
 */
@Composable
private fun FolderHubRowTrailingAction(
    selected: Boolean,
    optionsAlpha: Float,
    onOptionsClick: () -> Unit
) {
    val folderOptionsLabel = stringResource(R.string.cd_folder_options)
    val optionsEnabled = optionsAlpha > FolderRowOptionsVisibleAlpha
    Box(
        modifier = Modifier.width(BeamUi.minTouchTarget),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            FolderSelectionIndicator(
                selected = true,
                modifier = Modifier.clearAndSetSemantics {}
            )
        } else {
            val optionsSemanticsModifier = if (optionsEnabled) {
                Modifier.semantics {
                    role = Role.Button
                    contentDescription = folderOptionsLabel
                }
            } else {
                Modifier.clearAndSetSemantics {}
            }
            IconButton(
                onClick = onOptionsClick,
                enabled = optionsEnabled,
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .graphicsLayer { alpha = optionsAlpha }
                    .then(optionsSemanticsModifier)
            ) {
                Icon(
                    imageVector = BeamIcons.MoreVertical,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    }
}

private data class FolderHubRowContentState(
    val item: FolderHubItemUiModel,
    val isSystemFolder: Boolean,
    val isPinned: Boolean,
    val showPinnedIndicator: Boolean,
    val metaLabel: String,
    val selected: Boolean,
    val revealProgress: Float,
    val optionsAlpha: Float
)

private data class FolderRowSurfaceState(
    val containerColor: Color,
    val borderColor: Color,
    val scale: Float
)
