package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlin.math.roundToInt

enum class BeamSheetDetent {
    Collapsed,
    Expanded
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BeamDetentBottomSheet(
    detent: BeamSheetDetent,
    onDetentChange: (BeamSheetDetent) -> Unit,
    collapsedHeight: Dp,
    expandedHeight: Dp,
    modifier: Modifier = Modifier,
    containerColor: Color,
    contentColor: Color,
    border: BorderStroke? = null,
    collapsedContent: @Composable ColumnScope.() -> Unit,
    expandedContent: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val safeCollapsedHeight = collapsedHeight.coerceAtLeast(BeamUi.minTouchTarget)
    val safeExpandedHeight = expandedHeight.coerceAtLeast(safeCollapsedHeight + 1.dp)
    val state = remember(density) {
        AnchoredDraggableState(
            initialValue = detent,
            positionalThreshold = { distance -> distance * SheetSettleThreshold },
            velocityThreshold = { with(density) { SheetVelocityThreshold.toPx() } },
            snapAnimationSpec = spring(),
            decayAnimationSpec = exponentialDecay()
        )
    }
    val collapsedOffsetPx = with(density) {
        (safeExpandedHeight - safeCollapsedHeight).toPx()
    }

    LaunchedEffect(collapsedOffsetPx) {
        state.updateAnchors(
            DraggableAnchors {
                BeamSheetDetent.Expanded at 0f
                BeamSheetDetent.Collapsed at collapsedOffsetPx
            }
        )
    }
    LaunchedEffect(detent) {
        if (state.targetValue != detent) {
            state.animateTo(detent)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.settledValue }
            .collect { settled ->
                if (settled != detent) {
                    onDetentChange(settled)
                }
            }
    }

    val sheetOffset = if (state.offset.isNaN()) {
        collapsedOffsetPx
    } else {
        state.requireOffset()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(safeExpandedHeight)
                .anchoredDraggable(
                    state = state,
                    orientation = Orientation.Vertical
                )
                .then(
                    Modifier.offset {
                        IntOffset(x = 0, y = sheetOffset.roundToInt())
                    }
                ),
            shape = RoundedCornerShape(topStart = BeamRadius.sheet, topEnd = BeamRadius.sheet),
            color = containerColor,
            contentColor = contentColor,
            border = border,
            tonalElevation = BeamElevation.raised,
            shadowElevation = BeamElevation.floating
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                collapsedContent()
                expandedContent()
            }
        }
    }
}

private val SheetVelocityThreshold = 125.dp
private const val SheetSettleThreshold = 0.5f
