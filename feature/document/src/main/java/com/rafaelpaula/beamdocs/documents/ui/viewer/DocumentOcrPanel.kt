package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrPanelPosition
import kotlin.math.roundToInt

/** Fixed-size OCR overlay; moving its offset never changes the PDF constraints below. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DocumentOcrPanel(
    viewerState: DocumentViewerState,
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
    val position = viewerState.panelPosition
    val state = viewerState.rememberAnchoredDraggableState(density)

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

        OcrPanelStateEffects(
            viewerState = viewerState,
            draggableState = state,
            anchors = anchors,
            draggableAnchors = draggableAnchors,
            position = position
        )

        OcrPanelSheetLayer(
            viewerState = viewerState,
            draggableState = state,
            anchors = anchors,
            expandedHeight = expandedHeight,
            panelFocusRequester = panelFocusRequester,
            content = content
        )
    }
}

/**
 * Anchor installation and the three syncs that keep panel state and drag state
 * in agreement. They are kept together because they are the only writers of the
 * panel position while a drag, a fling or a predictive back is running.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OcrPanelStateEffects(
    viewerState: DocumentViewerState,
    draggableState: AnchoredDraggableState<OcrPanelPosition>,
    anchors: OcrPanelAnchorLayout,
    draggableAnchors: DraggableAnchors<OcrPanelPosition>,
    position: OcrPanelPosition
) {
    val predictiveBackCollapseGeneration = viewerState.predictiveBackCollapseGeneration
    LaunchedEffect(anchors, position) {
        viewerState.updateAnchors(
            newAnchors = draggableAnchors,
            newTarget = position
        )
    }
    var consumedPredictiveBackCollapseGeneration by remember { mutableStateOf(0) }
    LaunchedEffect(position, predictiveBackCollapseGeneration) {
        if (predictiveBackCollapseGeneration > consumedPredictiveBackCollapseGeneration) {
            consumedPredictiveBackCollapseGeneration = predictiveBackCollapseGeneration
            viewerState.snapPanelToCollapsed()
        } else if (draggableState.targetValue != position) {
            if (position == OcrPanelPosition.Collapsed) {
                viewerState.animatePanelTo(position)
            } else {
                traceViewerSection("OcrPanel.Open") {
                    viewerState.animatePanelTo(position)
                }
            }
        }
    }
    // Route/panel state follows the *settled* anchor only. A drag or fling
    // whose target is Collapsed keeps the sheet mounted and the collapsed
    // dock inert until the sheet actually settles, so the dock never lights
    // up mid-transition.
    LaunchedEffect(draggableState) {
        snapshotFlow { draggableState.settledValue }
            .collect { settled ->
                if (settled != viewerState.panelPosition) {
                    traceViewerSection("OcrPanel.Drag") {
                        viewerState.settlePanelAt(settled)
                    }
                }
            }
    }
    // Hoist the settled-collapsed condition (which needs the live drag
    // anchors) so the Detail-layout dock can gate its hit target on it. This
    // also covers a programmatic collapse whose animation is still running.
    LaunchedEffect(draggableState) {
        snapshotFlow {
            isCollapsedOcrDockInteractive(
                position = viewerState.panelPosition,
                currentValue = draggableState.currentValue,
                targetValue = draggableState.targetValue,
                isPredictiveBackInProgress = viewerState.isPredictiveBackInProgress
            )
        }.collect(viewerState::updateCollapsedDockInteractive)
    }
}

/**
 * The moving sheet itself: render offset, expansion progress and the semantics
 * that make the panel and the collapsed dock a single accessible target.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OcrPanelSheetLayer(
    viewerState: DocumentViewerState,
    draggableState: AnchoredDraggableState<OcrPanelPosition>,
    anchors: OcrPanelAnchorLayout,
    expandedHeight: Dp,
    panelFocusRequester: FocusRequester,
    content: @Composable (
        position: OcrPanelPosition,
        expansionProgress: Float,
        dragHandleModifier: Modifier
    ) -> Unit
) {
    val position = viewerState.panelPosition
    val isPredictiveBackInProgress = viewerState.isPredictiveBackInProgress
    // Anchors are installed by OcrPanelStateEffects; never call requireOffset before then.
    val offset = if (draggableState.offset.isNaN()) {
        anchors.collapsedOffsetPx
    } else {
        draggableState.requireOffset()
    }
    val renderedPredictiveProgress by animateFloatAsState(
        targetValue = if (isPredictiveBackInProgress) viewerState.predictiveBackProgress else 0f,
        animationSpec = if (isPredictiveBackInProgress) snap() else spring(),
        label = "ocrPanelPredictiveBack"
    )
    val predictiveStartOffset = when (viewerState.predictiveBackStartPosition) {
        OcrPanelPosition.Expanded -> anchors.expandedOffsetPx
        OcrPanelPosition.Half -> anchors.halfOffsetPx
        OcrPanelPosition.Collapsed -> anchors.collapsedOffsetPx
    }
    val renderedOffset =
        offset + (anchors.collapsedOffsetPx - predictiveStartOffset) * renderedPredictiveProgress
    val expansionProgress = ocrPanelExpansionProgress(
        collapsedOffsetPx = anchors.collapsedOffsetPx,
        renderedOffsetPx = renderedOffset
    )
    val isPanelOpen = position != OcrPanelPosition.Collapsed
    val ocrPaneTitle = stringResource(R.string.ocr_text_title)
    val collapsedDockLabel = stringResource(R.string.detail_ocr_show_recognized_text)
    val accessibilityActions = ocrPanelAccessibilityActions(
        viewerState = viewerState,
        position = position,
        expandLabel = stringResource(R.string.ocr_panel_expand),
        collapseLabel = stringResource(R.string.ocr_panel_collapse),
        closeLabel = stringResource(R.string.ocr_panel_close)
    )

    // Only the open/transitioning sheet is rendered here. Once settled at
    // Collapsed the overlay renders nothing and the collapsed dock, which
    // lives in the Detail layout, takes over the OCR hit target.
    val renderExpandedSheet = isOcrSheetMounted(
        position = position,
        currentValue = draggableState.currentValue,
        targetValue = draggableState.targetValue,
        isPredictiveBackInProgress = isPredictiveBackInProgress
    )
    if (!renderExpandedSheet) return

    val dragHandleModifier = ocrPanelDragHandleModifier(
        draggableState = draggableState,
        position = position,
        isPredictiveBackInProgress = isPredictiveBackInProgress,
        contentLabel = if (isPanelOpen) ocrPaneTitle else collapsedDockLabel,
        accessibilityActions = accessibilityActions
    )
    OcrPanelSheet(
        modifier = ocrPanelModifier(
            height = expandedHeight,
            renderedOffsetPx = renderedOffset,
            panelFocusRequester = panelFocusRequester,
            isPanelOpen = isPanelOpen,
            paneTitleLabel = ocrPaneTitle,
            collapsedDockLabel = collapsedDockLabel,
            accessibilityActions = accessibilityActions
        )
    ) {
        content(position, expansionProgress, dragHandleModifier)
    }
}

@Composable
private fun OcrPanelSheet(
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = BeamRadius.sheet, topEnd = BeamRadius.sheet),
        color = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text,
        tonalElevation = BeamElevation.none, // B-OCR-Tekst: a white sheet, no tonal tint
        shadowElevation = BeamElevation.none,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun ocrPanelDragHandleModifier(
    draggableState: AnchoredDraggableState<OcrPanelPosition>,
    position: OcrPanelPosition,
    isPredictiveBackInProgress: Boolean,
    contentLabel: String,
    accessibilityActions: List<CustomAccessibilityAction>
): Modifier = Modifier
    .anchoredDraggable(
        state = draggableState,
        orientation = Orientation.Vertical,
        enabled = isOcrPanelDragEnabled(
            position = position,
            currentValue = draggableState.currentValue,
            targetValue = draggableState.targetValue,
            isPredictiveBackInProgress = isPredictiveBackInProgress
        )
    )
    .semantics {
        contentDescription = contentLabel
        role = Role.Button
        customActions = accessibilityActions
    }

private fun ocrPanelModifier(
    height: Dp,
    renderedOffsetPx: Float,
    panelFocusRequester: FocusRequester,
    isPanelOpen: Boolean,
    paneTitleLabel: String,
    collapsedDockLabel: String,
    accessibilityActions: List<CustomAccessibilityAction>
): Modifier = Modifier
    .fillMaxWidth()
    .height(height)
    .offset { IntOffset(0, renderedOffsetPx.roundToInt()) }
    .focusRequester(panelFocusRequester)
    .focusable(enabled = isPanelOpen)
    .semantics {
        if (isPanelOpen) {
            paneTitle = paneTitleLabel
            customActions = accessibilityActions
        } else {
            contentDescription = collapsedDockLabel
            role = Role.Button
            customActions = accessibilityActions
        }
    }

private fun ocrPanelAccessibilityActions(
    viewerState: DocumentViewerState,
    position: OcrPanelPosition,
    expandLabel: String,
    collapseLabel: String,
    closeLabel: String
): List<CustomAccessibilityAction> {
    val isPanelOpen = position != OcrPanelPosition.Collapsed
    return buildList {
        if (position != OcrPanelPosition.Expanded) {
            add(
                CustomAccessibilityAction(expandLabel) {
                    if (isPanelOpen) {
                        viewerState.expandOcr()
                    } else {
                        viewerState.openOcr()
                    }
                    true
                }
            )
        }
        if (isPanelOpen && position == OcrPanelPosition.Expanded) {
            add(
                CustomAccessibilityAction(collapseLabel) {
                    viewerState.openOcr()
                    true
                }
            )
        }
        if (isPanelOpen) {
            add(
                CustomAccessibilityAction(closeLabel) {
                    viewerState.collapseOcr()
                    true
                }
            )
        }
    }
}

private val OcrPanelCollapsedHeight = 56.dp
private val OcrPanelHeaderHeight = 48.dp
private val OcrPanelMinHalfHeight = 248.dp
private val OcrPanelMinVisiblePdfHeight = 120.dp
