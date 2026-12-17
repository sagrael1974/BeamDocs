package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.input.pointer.PointerEventPass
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

@Composable
internal fun FolderHubRow(
    state: FolderHubRowState,
    actions: FolderHubRowActions
) {
    val palette = BeamColors.current
    val isLastInGroup = state.groupPosition == FolderGroupPosition.LAST ||
        state.groupPosition == FolderGroupPosition.SINGLE
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .folderGroupSurface(state.groupPosition)
    ) {
        FolderHubItemSurface(
            state = state,
            modifier = Modifier.fillMaxWidth(),
            onClick = actions.onClick,
            onOptionsClick = actions.onOptionsClick
        )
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

@Composable
private fun FolderHubItemSurface(
    state: FolderHubRowState,
    modifier: Modifier,
    onClick: () -> Unit,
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
    // An empty folder states its count like any other: `0 Dokumente` says what
    // the folder holds, where an empty line only looked like missing data.
    val metaLabel = documentCountLabel
    val pinnedLabel = stringResource(R.string.folder_pinned)
    val cardDescription = buildString {
        append(item.name)
        append(". ")
        append(metaLabel)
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
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            // A long press or a sideways drag ends without a click: no selection, no swipe (D3).
            // Main pass, after `clickable`: the three dots, a child, still answer a slow press.
            .noClickAfterLongPressOrDrag(PointerEventPass.Main)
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
                metaLabel = metaLabel
            ),
            onOptionsClick = onOptionsClick
        )
    }
}

private data class FolderRowSurfaceState(
    val containerColor: Color,
    val borderColor: Color,
    val scale: Float
)
