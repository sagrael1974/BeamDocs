package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrPanelPosition
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState

/**
 * Entry point for the future document workspace. It deliberately accepts PDF
 * content as a slot: [PdfViewerUiState] remains the sole owner of page, zoom
 * and pan state.
 *
 * [ocrPanelWidth] confines the OCR panel to a column at the end edge - the dock
 * column beside the page when the window is short. Unspecified keeps the
 * full-width sheet. Only the width changes; the anchors still follow the height.
 */
@Composable
fun DocumentViewer(
    state: DocumentViewerUiState,
    viewerState: DocumentViewerState,
    ocrActionFocusRequester: FocusRequester,
    collapsedPanelBottomInset: Dp = 0.dp,
    ocrPanelWidth: Dp = Dp.Unspecified,
    ocrPanel: @Composable (
        position: OcrPanelPosition,
        expansionProgress: Float,
        dragHandleModifier: Modifier
    ) -> Unit,
    content: @Composable (isOcrPanelOpen: Boolean) -> Unit
) {
    var panelWasOpen by remember { mutableStateOf(false) }
    val panelPosition = viewerState.panelPosition
    val isOcrPanelOpen = panelPosition != OcrPanelPosition.Collapsed
    val ocrPanelFocusRequester = remember { FocusRequester() }
    LaunchedEffect(panelPosition) {
        if (isOcrPanelOpen) {
            panelWasOpen = true
            ocrPanelFocusRequester.requestFocus()
        } else if (panelWasOpen) {
            ocrActionFocusRequester.requestFocus()
            panelWasOpen = false
        }
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().clipToBounds()
    ) {
        content(isOcrPanelOpen)
        DocumentOcrPanel(
            viewerState = viewerState,
            collapsedBottomInset = collapsedPanelBottomInset,
            panelFocusRequester = ocrPanelFocusRequester,
            modifier = if (ocrPanelWidth.isSpecified) {
                // The column sits inside the host's navigation-bar padding, so the panel
                // takes the same horizontal inset to stay over it.
                Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                    .width(ocrPanelWidth)
            } else {
                Modifier.fillMaxSize()
            },
            content = ocrPanel
        )
    }
}

private val OcrPanelVelocityThreshold = 125.dp
private const val OcrPanelSettleThreshold = 0.5f

/**
 * Keeps only the OCR panel position for the lifetime of the Detail back-stack
 * entry. This ViewModel has no SavedStateHandle, so process recreation starts
 * at [OcrPanelPosition.Collapsed] while configuration changes keep the value.
 */
@Stable
class DocumentViewerState internal constructor(
    private val panelPositionRetainer: OcrPanelPositionRetainer
) {
    var panelPosition by mutableStateOf(panelPositionRetainer.panelPosition)
        private set
    var predictiveBackProgress by mutableStateOf(0f)
        private set
    var predictiveBackStartPosition by mutableStateOf(OcrPanelPosition.Collapsed)
        private set
    var isPredictiveBackInProgress by mutableStateOf(false)
        private set
    var predictiveBackCollapseGeneration by mutableStateOf(0)
        private set
    var anchorsReady by mutableStateOf(false)
        private set
    var isPanelAnimationRunning by mutableStateOf(false)
        private set

    /**
     * Whether the collapsed OCR dock in the Detail layout may own the OCR hit
     * target. True only once the sheet has fully settled at Collapsed; the panel
     * keeps this in sync from the real drag anchors. Seeded from the retained
     * position so a fresh, already-collapsed entry shows the dock without a fade.
     */
    var isCollapsedDockInteractive by mutableStateOf(
        panelPositionRetainer.panelPosition == OcrPanelPosition.Collapsed
    )
        private set

    private var anchoredDraggableState: AnchoredDraggableState<OcrPanelPosition>? = null

    val handlesOcrBack: Boolean
        get() = panelPosition != OcrPanelPosition.Collapsed || isPredictiveBackInProgress

    fun onEvent(event: DocumentViewerEvent) {
        when (event) {
            DocumentViewerEvent.ShowOcr -> openOcr()
            DocumentViewerEvent.CollapseOcr -> collapseOcr()
            is DocumentViewerEvent.SetOcrPanelPosition -> updatePanelPosition(event.position)
        }
    }

    fun openOcr() {
        updatePanelPosition(OcrPanelPosition.Half)
    }

    fun expandOcr() {
        updatePanelPosition(OcrPanelPosition.Expanded)
    }

    fun collapseOcr() {
        updatePanelPosition(OcrPanelPosition.Collapsed)
    }

    fun handleBack(): DocumentViewerBackResult =
        if (panelPosition != OcrPanelPosition.Collapsed || isPredictiveBackInProgress) {
            collapseOcr()
            cancelPredictiveBack()
            DocumentViewerBackResult.OcrCollapsed
        } else {
            DocumentViewerBackResult.NavigateUp
        }

    fun beginPredictiveBack() {
        predictiveBackStartPosition = panelPosition
        predictiveBackProgress = 0f
        isPredictiveBackInProgress = true
    }

    fun updatePredictiveBack(progress: Float) {
        predictiveBackProgress = progress.coerceIn(0f, 1f)
    }

    fun cancelPredictiveBack() {
        isPredictiveBackInProgress = false
        predictiveBackProgress = 0f
    }

    fun commitPredictiveBackPanelDismissal() {
        collapseOcr()
        predictiveBackCollapseGeneration += 1
        isPredictiveBackInProgress = false
        predictiveBackProgress = 0f
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    internal fun rememberAnchoredDraggableState(
        density: Density
    ): AnchoredDraggableState<OcrPanelPosition> {
        val latestDensity by rememberUpdatedState(density)
        val state = remember {
            AnchoredDraggableState(
                initialValue = panelPosition,
                positionalThreshold = { distance -> distance * OcrPanelSettleThreshold },
                velocityThreshold = { with(latestDensity) { OcrPanelVelocityThreshold.toPx() } },
                snapAnimationSpec = spring(dampingRatio = 1f, stiffness = 500f),
                decayAnimationSpec = exponentialDecay()
            )
        }
        DisposableEffect(state) {
            anchoredDraggableState = state
            onDispose {
                if (anchoredDraggableState === state) {
                    anchoredDraggableState = null
                    anchorsReady = false
                    isPanelAnimationRunning = false
                }
            }
        }
        return state
    }

    @OptIn(ExperimentalFoundationApi::class)
    internal fun updateAnchors(
        newAnchors: DraggableAnchors<OcrPanelPosition>,
        newTarget: OcrPanelPosition
    ) {
        anchoredDraggableState?.updateAnchors(
            newAnchors = newAnchors,
            newTarget = newTarget
        )
        anchorsReady = true
    }

    @OptIn(ExperimentalFoundationApi::class)
    internal suspend fun animatePanelTo(position: OcrPanelPosition) {
        val state = anchoredDraggableState ?: return
        isPanelAnimationRunning = true
        try {
            state.animateTo(position)
        } finally {
            isPanelAnimationRunning = false
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    internal suspend fun snapPanelToCollapsed() {
        anchoredDraggableState?.snapTo(OcrPanelPosition.Collapsed)
        collapseOcr()
    }

    @OptIn(ExperimentalFoundationApi::class)
    internal fun dispatchPanelDragDelta(deltaY: Float): Float {
        val state = anchoredDraggableState ?: return 0f
        if (isPredictiveBackInProgress || deltaY <= 0f) return 0f
        return state.dispatchRawDelta(deltaY)
    }

    @OptIn(ExperimentalFoundationApi::class)
    internal suspend fun settlePanelWithVelocity(velocityY: Float): Float {
        val state = anchoredDraggableState ?: return 0f
        if (isPredictiveBackInProgress || velocityY <= 0f) return 0f
        state.settle(velocityY)
        return velocityY
    }

    internal fun settlePanelAt(position: OcrPanelPosition) {
        updatePanelPosition(position)
    }

    internal fun updateCollapsedDockInteractive(value: Boolean) {
        if (isCollapsedDockInteractive != value) {
            isCollapsedDockInteractive = value
        }
    }

    private fun updatePanelPosition(position: OcrPanelPosition) {
        panelPosition = position
        panelPositionRetainer.panelPosition = position
    }
}

/**
 * The default [viewModel] owner is the current Detail NavBackStackEntry. Do
 * not replace this with rememberSaveable or SavedStateHandle: neither is the
 * lifecycle contract for the panel position.
 */
@Composable
fun rememberDocumentViewerState(): DocumentViewerState {
    val retainer: OcrPanelPositionRetainer = viewModel()
    return remember(retainer) { DocumentViewerState(retainer) }
}

internal class OcrPanelPositionRetainer : ViewModel() {
    var panelPosition: OcrPanelPosition = OcrPanelPosition.Collapsed
}

enum class DocumentViewerBackResult {
    OcrCollapsed,
    NavigateUp
}
