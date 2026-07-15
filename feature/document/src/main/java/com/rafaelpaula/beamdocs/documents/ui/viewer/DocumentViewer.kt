package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlin.math.roundToInt

/**
 * Entry point for the future document workspace. It deliberately accepts PDF
 * content as a slot: [PdfViewerUiState] remains the sole owner of page, zoom
 * and pan state.
 */
@Composable
fun DocumentViewer(
    state: DocumentViewerUiState,
    viewerState: DocumentViewerState,
    ocrActionFocusRequester: FocusRequester,
    collapsedPanelBottomInset: Dp = 0.dp,
    ocrPanel: @Composable (
        position: OcrPanelPosition,
        expansionProgress: Float,
        dragHandleModifier: Modifier
    ) -> Unit,
    content: @Composable (isOcrPanelOpen: Boolean) -> Unit
) {
    var panelWasOpen by remember { mutableStateOf(false) }
    val isOcrPanelOpen = state.panelPosition != OcrPanelPosition.Collapsed
    val ocrPanelFocusRequester = remember { FocusRequester() }
    LaunchedEffect(state.panelPosition) {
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
            position = state.panelPosition,
            onPositionChange = { viewerState.onEvent(DocumentViewerEvent.SetOcrPanelPosition(it)) },
            predictiveBackProgress = viewerState.predictiveBackProgress,
            predictiveBackStartPosition = viewerState.predictiveBackStartPosition,
            predictiveBackCollapseGeneration = viewerState.predictiveBackCollapseGeneration,
            isPredictiveBackInProgress = viewerState.isPredictiveBackInProgress,
            collapsedBottomInset = collapsedPanelBottomInset,
            panelFocusRequester = ocrPanelFocusRequester,
            modifier = Modifier.fillMaxSize(),
            content = ocrPanel
        )
    }
}

/** Fixed-size OCR overlay; moving its offset never changes the PDF constraints below. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DocumentOcrPanel(
    position: OcrPanelPosition,
    onPositionChange: (OcrPanelPosition) -> Unit,
    predictiveBackProgress: Float,
    predictiveBackStartPosition: OcrPanelPosition,
    predictiveBackCollapseGeneration: Int,
    isPredictiveBackInProgress: Boolean,
    collapsedBottomInset: Dp,
    panelFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    content: @Composable (
        position: OcrPanelPosition,
        expansionProgress: Float,
        dragHandleModifier: Modifier
    ) -> Unit
) {
    val density = LocalDensity.current
    val latestDensity by rememberUpdatedState(density)
    val latestPosition by rememberUpdatedState(position)
    val latestOnPositionChange by rememberUpdatedState(onPositionChange)
    val palette = BeamColors.current
    val state = remember {
        AnchoredDraggableState(
            initialValue = position,
            positionalThreshold = { distance -> distance * OcrPanelSettleThreshold },
            velocityThreshold = { with(latestDensity) { OcrPanelVelocityThreshold.toPx() } },
            snapAnimationSpec = spring(dampingRatio = 1f, stiffness = 500f),
            decayAnimationSpec = exponentialDecay()
        )
    }

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        val expandedHeight = maxHeight
        val navigationInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()
        val anchors = with(density) {
            calculateOcrPanelAnchors(
                workspaceHeightPx = constraints.maxHeight.toFloat(),
                navigationInsetPx = navigationInsetPx,
                collapsedHeightPx = OcrPanelCollapsedHeight.toPx(),
                collapsedBottomInsetPx = collapsedBottomInset.toPx(),
                headerHeightPx = OcrPanelHeaderHeight.toPx(),
                minVisiblePdfHeightPx = OcrPanelMinVisiblePdfHeight.toPx(),
                minHalfHeightPx = OcrPanelMinHalfHeight.toPx()
            )
        }

        val draggableAnchors = DraggableAnchors {
            OcrPanelPosition.Expanded at anchors.expandedOffsetPx
            OcrPanelPosition.Half at anchors.halfOffsetPx
            OcrPanelPosition.Collapsed at anchors.collapsedOffsetPx
        }
        LaunchedEffect(anchors, position) {
            state.updateAnchors(
                newAnchors = draggableAnchors,
                newTarget = position
            )
        }
        var consumedPredictiveBackCollapseGeneration by remember { mutableStateOf(0) }
        LaunchedEffect(position, predictiveBackCollapseGeneration) {
            if (predictiveBackCollapseGeneration > consumedPredictiveBackCollapseGeneration) {
                consumedPredictiveBackCollapseGeneration = predictiveBackCollapseGeneration
                state.snapTo(OcrPanelPosition.Collapsed)
            } else if (state.targetValue != position) {
                if (position == OcrPanelPosition.Collapsed) {
                    state.animateTo(position)
                } else {
                    traceViewerSection("OcrPanel.Open") {
                        state.animateTo(position)
                    }
                }
            }
        }
        LaunchedEffect(state) {
            snapshotFlow { state.settledValue }
                .collect { settled ->
                    if (settled != latestPosition) {
                        traceViewerSection("OcrPanel.Drag") {
                            latestOnPositionChange(settled)
                        }
                    }
                }
        }
        LaunchedEffect(state) {
            snapshotFlow { state.targetValue }
                .collect { target ->
                    if (
                        target == OcrPanelPosition.Collapsed &&
                        state.currentValue != OcrPanelPosition.Collapsed &&
                        latestPosition != OcrPanelPosition.Collapsed
                    ) {
                        latestOnPositionChange(OcrPanelPosition.Collapsed)
                    }
                }
        }

        // Anchors are installed above; never call requireOffset before then.
        val offset = if (state.offset.isNaN()) anchors.collapsedOffsetPx else state.requireOffset()
        val renderedPredictiveProgress by animateFloatAsState(
            targetValue = if (isPredictiveBackInProgress) predictiveBackProgress else 0f,
            animationSpec = if (isPredictiveBackInProgress) androidx.compose.animation.core.snap() else spring(),
            label = "ocrPanelPredictiveBack"
        )
        val predictiveStartOffset = when (predictiveBackStartPosition) {
            OcrPanelPosition.Expanded -> anchors.expandedOffsetPx
            OcrPanelPosition.Half -> anchors.halfOffsetPx
            OcrPanelPosition.Collapsed -> anchors.collapsedOffsetPx
        }
        val predictiveRenderOffset =
            (anchors.collapsedOffsetPx - predictiveStartOffset) * renderedPredictiveProgress
        val renderedOffset = offset + predictiveRenderOffset
        val expansionProgress = if (anchors.collapsedOffsetPx > 0f) {
            ((anchors.collapsedOffsetPx - renderedOffset) / anchors.collapsedOffsetPx)
                .coerceIn(0f, 1f)
        } else {
            1f
        }
        val dragHandleModifier = Modifier.anchoredDraggable(
            state = state,
            orientation = Orientation.Vertical,
            enabled = !isPredictiveBackInProgress
        )
        val isPanelOpen = position != OcrPanelPosition.Collapsed
        val renderExpandedSheet = isPredictiveBackInProgress ||
            position != OcrPanelPosition.Collapsed ||
            state.currentValue != OcrPanelPosition.Collapsed ||
            state.targetValue != OcrPanelPosition.Collapsed
        val expandPanelLabel = stringResource(R.string.ocr_panel_expand)
        val collapsePanelLabel = stringResource(R.string.ocr_panel_collapse)
        val closePanelLabel = stringResource(R.string.ocr_panel_close)
        val ocrPaneTitle = stringResource(R.string.ocr_text_title)
        val panelAccessibilityActions = buildList {
            if (isPanelOpen && position != OcrPanelPosition.Expanded) {
                add(CustomAccessibilityAction(expandPanelLabel) {
                    onPositionChange(OcrPanelPosition.Expanded)
                    true
                })
            }
            if (position == OcrPanelPosition.Expanded) {
                add(CustomAccessibilityAction(collapsePanelLabel) {
                    onPositionChange(OcrPanelPosition.Half)
                    true
                })
            }
            if (isPanelOpen) {
                add(CustomAccessibilityAction(closePanelLabel) {
                    onPositionChange(OcrPanelPosition.Collapsed)
                    true
                })
            }
        }
        val panelModifier = Modifier
            .fillMaxWidth()
            .height(if (renderExpandedSheet) expandedHeight else OcrPanelCollapsedHeight)
            .offset { IntOffset(0, renderedOffset.roundToInt()) }
            .focusRequester(panelFocusRequester)
            .focusable(enabled = isPanelOpen)
            .semantics {
                if (isPanelOpen) {
                    paneTitle = ocrPaneTitle
                    customActions = panelAccessibilityActions
                }
            }

        if (renderExpandedSheet) {
            Surface(
                modifier = panelModifier,
                shape = RoundedCornerShape(topStart = BeamRadius.sheet, topEnd = BeamRadius.sheet),
                color = if (palette.isDark) palette.surfaceRaised else palette.surface,
                contentColor = palette.text,
                tonalElevation = BeamElevation.raised,
                shadowElevation = BeamElevation.none,
                border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    content(position, expansionProgress, dragHandleModifier)
                }
            }
        } else {
            Box(modifier = panelModifier) {
                content(position, expansionProgress, dragHandleModifier)
            }
        }
    }
}

private val OcrPanelCollapsedHeight = 56.dp
private val OcrPanelHeaderHeight = 48.dp
private val OcrPanelMinHalfHeight = 248.dp
private val OcrPanelMinVisiblePdfHeight = 120.dp
private val OcrPanelVelocityThreshold = 125.dp
private const val OcrPanelHalfHeightFraction = 0.56f
private const val OcrPanelSettleThreshold = 0.5f

internal data class OcrPanelAnchorLayout(
    val expandedOffsetPx: Float,
    val halfOffsetPx: Float,
    val collapsedOffsetPx: Float
)

internal fun calculateOcrPanelAnchors(
    workspaceHeightPx: Float,
    navigationInsetPx: Float,
    collapsedHeightPx: Float,
    collapsedBottomInsetPx: Float = 0f,
    headerHeightPx: Float,
    minVisiblePdfHeightPx: Float,
    minHalfHeightPx: Float
): OcrPanelAnchorLayout {
    val safeWorkspaceHeight = workspaceHeightPx.coerceAtLeast(1f)
    val safeNavigationInset = navigationInsetPx.coerceAtLeast(0f)
    val safeCollapsedHeight = collapsedHeightPx
        .coerceAtLeast(headerHeightPx)
        .coerceAtLeast(1f)
    val safeCollapsedBottomInset = collapsedBottomInsetPx.coerceAtLeast(0f)
    val collapsedVisibleHeight = (safeCollapsedHeight + safeNavigationInset)
        .coerceAtMost(safeWorkspaceHeight)
    val collapsedOffset = (safeWorkspaceHeight - collapsedVisibleHeight - safeCollapsedBottomInset)
        .coerceAtLeast(0f)
    val maxHalfVisibleHeight = (safeWorkspaceHeight - minVisiblePdfHeightPx.coerceAtLeast(0f))
        .coerceAtLeast(collapsedVisibleHeight + 1f)
    val preferredHalfVisibleHeight = (safeWorkspaceHeight * OcrPanelHalfHeightFraction)
        .coerceAtLeast(minHalfHeightPx)
        .coerceIn(collapsedVisibleHeight + 1f, maxHalfVisibleHeight)
    val halfOffset = (safeWorkspaceHeight - preferredHalfVisibleHeight)
        .coerceIn(0f, collapsedOffset)

    return OcrPanelAnchorLayout(
        expandedOffsetPx = 0f,
        halfOffsetPx = halfOffset,
        collapsedOffsetPx = collapsedOffset
    )
}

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

    val handlesOcrBack: Boolean
        get() = panelPosition != OcrPanelPosition.Collapsed || isPredictiveBackInProgress

    fun onEvent(event: DocumentViewerEvent) {
        when (event) {
            DocumentViewerEvent.ShowOcr -> updatePanelPosition(OcrPanelPosition.Half)
            DocumentViewerEvent.CollapseOcr -> updatePanelPosition(OcrPanelPosition.Collapsed)
            is DocumentViewerEvent.SetOcrPanelPosition -> updatePanelPosition(event.position)
            DocumentViewerEvent.RetryOcr -> Unit
        }
    }

    fun handleBack(): DocumentViewerBackResult =
        if (panelPosition != OcrPanelPosition.Collapsed || isPredictiveBackInProgress) {
            updatePanelPosition(OcrPanelPosition.Collapsed)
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
        updatePanelPosition(OcrPanelPosition.Collapsed)
        predictiveBackCollapseGeneration += 1
        isPredictiveBackInProgress = false
        predictiveBackProgress = 0f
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
