package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun FolderHubSwipeRevealRow(
    enabled: Boolean,
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onOptionsClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Float, () -> Unit, Boolean) -> Unit
) {
    val revealWidth = BeamUi.folderRevealWidth
    val revealSurfaceWidth = revealWidth + BeamUi.space16
    val revealWidthPx = with(LocalDensity.current) { revealWidth.toPx() }
    val updatedIsOpen by rememberUpdatedState(isOpen)
    val updatedOnOpenChange by rememberUpdatedState(onOpenChange)
    val updatedOnOptionsClick by rememberUpdatedState(onOptionsClick)
    var offsetPx by remember { mutableStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragStartedOpen by remember { mutableStateOf(false) }
    val animatedOffsetPx by animateFloatAsState(
        targetValue = if (enabled) offsetPx else 0f,
        animationSpec = BeamMotion.fast(),
        label = "folder_swipe_reveal_offset"
    )
    val revealProgress = folderRevealProgress(animatedOffsetPx, revealWidthPx)
    val closeReveal = {
        offsetPx = 0f
        updatedOnOpenChange(false)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(enabled, revealWidthPx) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragStartedOpen = updatedIsOpen
                        if (updatedIsOpen) {
                            offsetPx = -revealWidthPx
                        }
                        updatedOnOpenChange(true)
                    },
                    onDragEnd = {
                        isDragging = false
                        val shouldOpen = shouldOpenFolderReveal(offsetPx, revealWidthPx)
                        offsetPx = folderRevealSettledOffset(shouldOpen, revealWidthPx)
                        updatedOnOpenChange(shouldOpen)
                    },
                    onDragCancel = {
                        isDragging = false
                        offsetPx = folderRevealSettledOffset(dragStartedOpen, revealWidthPx)
                        updatedOnOpenChange(dragStartedOpen)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        offsetPx = folderRevealDragOffset(offsetPx, dragAmount, revealWidthPx)
                    }
                )
            }
    ) {
        content(
            revealProgress,
            closeReveal,
            isOpen || revealProgress > FolderRevealOpenProgressEpsilon
        )
        FolderRevealOptionsSurface(
            revealProgress = revealProgress,
            revealWidth = revealWidth,
            revealSurfaceWidth = revealSurfaceWidth,
            modifier = Modifier.align(Alignment.CenterEnd),
            onClick = {
                offsetPx = 0f
                updatedOnOpenChange(false)
                updatedOnOptionsClick()
            }
        )
    }
    LaunchedEffect(enabled, isOpen, revealWidthPx) {
        if (!enabled) {
            offsetPx = 0f
        } else if (!isDragging) {
            offsetPx = folderRevealSettledOffset(isOpen, revealWidthPx)
        }
    }
}

/** The options affordance the swipe uncovers; it grows with the reveal progress. */
@Composable
private fun FolderRevealOptionsSurface(
    revealProgress: Float,
    revealWidth: Dp,
    revealSurfaceWidth: Dp,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    val revealVisibleWidth = if (revealProgress > 0f) {
        revealSurfaceWidth * revealProgress
    } else {
        0.dp
    }
    Surface(
        onClick = onClick,
        enabled = revealProgress > FolderRevealActionEnabledProgress,
        modifier = modifier
            .width(revealVisibleWidth)
            .heightIn(min = BeamUi.folderHubRowMinHeight),
        color = BeamSurface.groupInset.copy(alpha = if (palette.isDark) 0.86f else 0.72f),
        contentColor = palette.primaryLabel,
        shape = RoundedCornerShape(
            topStart = 0.dp,
            topEnd = BeamRadius.lg,
            bottomEnd = BeamRadius.lg,
            bottomStart = 0.dp
        ),
        border = null
    ) {
        Box(
            modifier = Modifier
                .width(revealSurfaceWidth)
                .heightIn(min = BeamUi.folderHubRowMinHeight)
                .graphicsLayer { alpha = folderRevealContentAlpha(revealProgress) },
            contentAlignment = Alignment.CenterEnd
        ) {
            Column(
                modifier = Modifier
                    .width(revealWidth)
                    .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4, Alignment.CenterVertically)
            ) {
                Icon(
                    imageVector = BeamIcons.MoreVertical,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Text(
                    text = stringResource(R.string.folder_swipe_options),
                    style = BeamType.caption,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
