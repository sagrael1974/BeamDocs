package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemKind
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderRootMetaKind
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderRootMetaKind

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
                thickness = BeamUi.borderHairline,
                color = palette.borderSoft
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

private data class FolderRowSurfaceState(
    val containerColor: Color,
    val borderColor: Color,
    val scale: Float
)
