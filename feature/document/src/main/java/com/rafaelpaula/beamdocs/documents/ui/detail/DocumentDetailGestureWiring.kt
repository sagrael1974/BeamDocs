package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerState
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrPanelPosition
import com.rafaelpaula.beamdocs.documents.ui.viewer.traceViewerSection

/**
 * One always-composed Back owner for Detail. It deliberately keeps the
 * draggable offset untouched: predictive progress is only a render-layer
 * translation owned by [DocumentViewerState].
 */
@Composable
internal fun DocumentDetailPredictiveBackHandler(
    enabled: Boolean,
    viewerState: DocumentViewerState,
    onNavigateBack: () -> Unit
) {
    PredictiveBackHandler(enabled = enabled) { progressEvents ->
        val startedPosition = viewerState.panelPosition
        var completed = false
        viewerState.beginPredictiveBack()
        try {
            progressEvents.collect { event ->
                viewerState.updatePredictiveBack(event.progress)
            }
            completed = true
            if (startedPosition == OcrPanelPosition.Collapsed) {
                viewerState.cancelPredictiveBack()
                traceViewerSection("DocumentDetail.Exit") {
                    onNavigateBack()
                }
            } else {
                viewerState.commitPredictiveBackPanelDismissal()
            }
        } finally {
            if (!completed) {
                viewerState.cancelPredictiveBack()
            }
        }
    }
}

/**
 * With OCR collapsed Detail has nothing of its own left to close, so Back
 * belongs to the navigation host when it can pop the route: the gesture then
 * drags the whole screen off to the right and a cancelled one leaves it in
 * place. An open or opening OCR panel keeps Back here, so it closes first.
 */
internal fun leavesCollapsedBackToNavigation(
    navigationOwnsCollapsedBack: Boolean,
    viewerState: DocumentViewerState
): Boolean = leavesCollapsedBackToNavigation(
    navigationOwnsCollapsedBack = navigationOwnsCollapsedBack,
    panelPosition = viewerState.panelPosition,
    predictiveBackInProgress = viewerState.isPredictiveBackInProgress
)

internal fun leavesCollapsedBackToNavigation(
    navigationOwnsCollapsedBack: Boolean,
    panelPosition: OcrPanelPosition,
    predictiveBackInProgress: Boolean
): Boolean =
    navigationOwnsCollapsedBack &&
        panelPosition == OcrPanelPosition.Collapsed &&
        !predictiveBackInProgress

/**
 * Hands the OCR body's leftover scroll and fling to the panel, so dragging the
 * text content past its edge keeps moving the panel itself.
 */
@Composable
internal fun rememberOcrBodyNestedScrollConnection(
    viewerState: DocumentViewerState
): NestedScrollConnection = remember(viewerState) {
    object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            val consumedY = viewerState.dispatchPanelDragDelta(available.y)
            return if (consumedY == 0f) {
                Offset.Zero
            } else {
                Offset(x = 0f, y = consumedY)
            }
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            val consumedY = viewerState.settlePanelWithVelocity(available.y)
            return if (consumedY == 0f) {
                Velocity.Zero
            } else {
                Velocity(x = 0f, y = consumedY)
            }
        }
    }
}
