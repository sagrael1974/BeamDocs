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
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubRhythm

@Composable
internal fun FolderHubSwipeRevealRow(
    enabled: Boolean,
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onOptionsClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Float, () -> Unit, Boolean) -> Unit
) {
    val revealWidth = FolderHubRhythm.folderRevealWidth
    val revealOverlap = BeamUi.space16
    val revealSurfaceWidth = revealWidth + revealOverlap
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
    val revealProgress = if (revealWidthPx > 0f) {
        (-animatedOffsetPx / revealWidthPx).coerceIn(0f, 1f)
    } else {
        0f
    }
    val revealVisibleWidth = if (revealProgress > 0f) {
        revealSurfaceWidth * revealProgress
    } else {
        0.dp
    }
    val revealContentAlpha = ((revealProgress - 0.10f) / 0.90f).coerceIn(0f, 1f)
    val palette = BeamColors.current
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
                        val shouldOpen = offsetPx <= -revealWidthPx * 0.60f
                        offsetPx = if (shouldOpen) {
                            -revealWidthPx
                        } else {
                            0f
                        }
                        updatedOnOpenChange(shouldOpen)
                    },
                    onDragCancel = {
                        isDragging = false
                        offsetPx = if (dragStartedOpen) -revealWidthPx else 0f
                        updatedOnOpenChange(dragStartedOpen)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        offsetPx = (offsetPx + dragAmount).coerceIn(-revealWidthPx, 0f)
                    }
                )
            }
    ) {
        content(revealProgress, closeReveal, isOpen || revealProgress > 0.02f)
        Surface(
            onClick = {
                offsetPx = 0f
                updatedOnOpenChange(false)
                updatedOnOptionsClick()
            },
            enabled = revealProgress > 0.88f,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(revealVisibleWidth)
                .heightIn(min = FolderHubRhythm.folderRowMinHeight),
            color = palette.surfaceMuted.copy(alpha = if (palette.isDark) 0.86f else 0.72f),
            contentColor = palette.primary,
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
                    .heightIn(min = FolderHubRhythm.folderRowMinHeight)
                    .graphicsLayer { alpha = revealContentAlpha },
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(
                    modifier = Modifier
                        .width(revealWidth)
                        .padding(horizontal = BeamUi.space12, vertical = FolderHubRhythm.folderRowVerticalPadding),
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
    LaunchedEffect(enabled, isOpen, revealWidthPx) {
        if (!enabled) {
            offsetPx = 0f
        } else if (!isDragging) {
            offsetPx = if (isOpen) -revealWidthPx else 0f
        }
    }
}
