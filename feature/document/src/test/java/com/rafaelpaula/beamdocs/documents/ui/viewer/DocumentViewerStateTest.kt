package com.rafaelpaula.beamdocs.documents.ui.viewer

import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrPanelPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentViewerStateTest {
    @Test
    fun `retains panel position for a recreated state holder in the same entry`() {
        val retainer = OcrPanelPositionRetainer()
        val firstState = DocumentViewerState(retainer)

        firstState.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Expanded))
        val recreatedState = DocumentViewerState(retainer)

        assertEquals(OcrPanelPosition.Expanded, recreatedState.panelPosition)
    }

    @Test
    fun `new entry starts collapsed after process recreation`() {
        val restoredProcessState = DocumentViewerState(OcrPanelPositionRetainer())

        assertEquals(OcrPanelPosition.Collapsed, restoredProcessState.panelPosition)
    }

    @Test
    fun `show and collapse events move between the stable OCR detents`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())

        assertTrue(!state.handlesOcrBack)

        state.onEvent(DocumentViewerEvent.ShowOcr)
        assertEquals(OcrPanelPosition.Half, state.panelPosition)
        assertTrue(state.handlesOcrBack)

        state.onEvent(DocumentViewerEvent.CollapseOcr)
        assertEquals(OcrPanelPosition.Collapsed, state.panelPosition)
        assertTrue(!state.handlesOcrBack)
    }

    @Test
    fun `rapid OCR direction changes keep the latest logical detent`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())

        state.onEvent(DocumentViewerEvent.ShowOcr)
        state.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Expanded))
        state.onEvent(DocumentViewerEvent.CollapseOcr)
        state.onEvent(DocumentViewerEvent.ShowOcr)

        assertEquals(OcrPanelPosition.Half, state.panelPosition)
        assertTrue(state.handlesOcrBack)
    }

    @Test
    fun `handleBack collapses open OCR before allowing route navigation`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())

        state.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Expanded))

        assertEquals(DocumentViewerBackResult.OcrCollapsed, state.handleBack())
        assertEquals(OcrPanelPosition.Collapsed, state.panelPosition)
        assertTrue(!state.handlesOcrBack)
        assertEquals(DocumentViewerBackResult.NavigateUp, state.handleBack())
    }

    @Test
    fun `normal collapse does not request predictive back snap`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())

        state.onEvent(DocumentViewerEvent.ShowOcr)
        state.onEvent(DocumentViewerEvent.CollapseOcr)

        assertEquals(0, state.predictiveBackCollapseGeneration)
    }

    @Test
    fun `cancelled predictive back keeps the panel at its starting detent`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())
        state.onEvent(DocumentViewerEvent.ShowOcr)

        state.beginPredictiveBack()
        assertTrue(state.handlesOcrBack)
        state.updatePredictiveBack(0.7f)
        state.cancelPredictiveBack()

        assertEquals(OcrPanelPosition.Half, state.panelPosition)
        assertEquals(0f, state.predictiveBackProgress)
        assertTrue(state.handlesOcrBack)
    }

    @Test
    fun `predictive back progress is clamped for overscroll and stale frame input`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())
        state.onEvent(DocumentViewerEvent.ShowOcr)

        state.beginPredictiveBack()
        state.updatePredictiveBack(-0.4f)
        assertEquals(0f, state.predictiveBackProgress)

        state.updatePredictiveBack(1.7f)
        assertEquals(1f, state.predictiveBackProgress)
    }

    @Test
    fun `committed predictive back collapses an open OCR panel`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())
        state.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Expanded))

        state.beginPredictiveBack()
        state.updatePredictiveBack(1f)
        state.commitPredictiveBackPanelDismissal()

        assertEquals(OcrPanelPosition.Collapsed, state.panelPosition)
        assertEquals(0f, state.predictiveBackProgress)
        assertEquals(1, state.predictiveBackCollapseGeneration)
        assertTrue(!state.handlesOcrBack)
    }

    @Test
    fun `predictive back started from collapsed state stays eligible for stale handler completion`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())

        state.beginPredictiveBack()

        assertEquals(OcrPanelPosition.Collapsed, state.panelPosition)
        assertTrue(state.handlesOcrBack)

        state.cancelPredictiveBack()

        assertTrue(!state.handlesOcrBack)
    }

    @Test
    fun `stale second back in the same frame does not leave predictive state active`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())

        state.beginPredictiveBack()
        state.updatePredictiveBack(1f)
        state.cancelPredictiveBack()

        assertEquals(OcrPanelPosition.Collapsed, state.panelPosition)
        assertEquals(0f, state.predictiveBackProgress)
        assertTrue(!state.handlesOcrBack)
        assertEquals(DocumentViewerBackResult.NavigateUp, state.handleBack())
    }

    @Test
    fun `top bar back during predictive OCR dismissal collapses and clears transient progress`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())
        state.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Expanded))

        state.beginPredictiveBack()
        state.updatePredictiveBack(0.6f)

        assertEquals(DocumentViewerBackResult.OcrCollapsed, state.handleBack())
        assertEquals(OcrPanelPosition.Collapsed, state.panelPosition)
        assertEquals(0f, state.predictiveBackProgress)
        assertTrue(!state.handlesOcrBack)
        assertEquals(DocumentViewerBackResult.NavigateUp, state.handleBack())
    }

    @Test
    fun `new predictive back gesture starts from the latest OCR detent`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())
        state.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Expanded))

        state.beginPredictiveBack()
        state.cancelPredictiveBack()
        state.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Half))
        state.beginPredictiveBack()

        assertEquals(OcrPanelPosition.Half, state.predictiveBackStartPosition)
    }

    @Test
    fun `anchors keep expanded under top and collapsed above navigation inset`() {
        val anchors = calculateOcrPanelAnchors(
            workspaceHeightPx = 1_000f,
            navigationInsetPx = 48f,
            collapsedHeightPx = 56f,
            headerHeightPx = 48f,
            minVisiblePdfHeightPx = 120f,
            minHalfHeightPx = 248f
        )

        assertEquals(0f, anchors.expandedOffsetPx)
        assertEquals(896f, anchors.collapsedOffsetPx)
        assertEquals(440f, anchors.halfOffsetPx)
        assertTrue(anchors.expandedOffsetPx < anchors.halfOffsetPx)
        assertTrue(anchors.halfOffsetPx < anchors.collapsedOffsetPx)
    }

    @Test
    fun `anchors preserve logical ordering on compact layouts`() {
        val anchors = calculateOcrPanelAnchors(
            workspaceHeightPx = 220f,
            navigationInsetPx = 32f,
            collapsedHeightPx = 56f,
            headerHeightPx = 80f,
            minVisiblePdfHeightPx = 160f,
            minHalfHeightPx = 248f
        )

        assertEquals(0f, anchors.expandedOffsetPx)
        assertTrue(anchors.halfOffsetPx >= anchors.expandedOffsetPx)
        assertTrue(anchors.collapsedOffsetPx >= anchors.halfOffsetPx)
        assertEquals(108f, anchors.collapsedOffsetPx)
    }

    @Test
    fun `collapsed bottom inset reserves fixed controls below the OCR dock`() {
        val anchors = calculateOcrPanelAnchors(
            workspaceHeightPx = 1_000f,
            navigationInsetPx = 48f,
            collapsedHeightPx = 56f,
            collapsedBottomInsetPx = 106f,
            headerHeightPx = 48f,
            minVisiblePdfHeightPx = 120f,
            minHalfHeightPx = 248f
        )

        assertEquals(790f, anchors.collapsedOffsetPx)
        assertTrue(anchors.expandedOffsetPx < anchors.halfOffsetPx)
        assertTrue(anchors.halfOffsetPx < anchors.collapsedOffsetPx)
    }

    @Test
    fun `collapsed bottom inset preserves anchor ordering on landscape height`() {
        val anchors = calculateOcrPanelAnchors(
            workspaceHeightPx = 620f,
            navigationInsetPx = 32f,
            collapsedHeightPx = 56f,
            collapsedBottomInsetPx = 106f,
            headerHeightPx = 48f,
            minVisiblePdfHeightPx = 120f,
            minHalfHeightPx = 248f
        )

        assertEquals(0f, anchors.expandedOffsetPx)
        assertTrue(anchors.expandedOffsetPx < anchors.halfOffsetPx)
        assertTrue(anchors.halfOffsetPx < anchors.collapsedOffsetPx)
    }

    @Test
    fun `anchor recalculation after rotation preserves the selected logical position`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())
        state.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Half))

        val portraitAnchors = calculateOcrPanelAnchors(
            workspaceHeightPx = 1_200f,
            navigationInsetPx = 48f,
            collapsedHeightPx = 56f,
            headerHeightPx = 48f,
            minVisiblePdfHeightPx = 120f,
            minHalfHeightPx = 248f
        )
        val landscapeAnchors = calculateOcrPanelAnchors(
            workspaceHeightPx = 620f,
            navigationInsetPx = 32f,
            collapsedHeightPx = 56f,
            headerHeightPx = 48f,
            minVisiblePdfHeightPx = 120f,
            minHalfHeightPx = 248f
        )

        assertEquals(OcrPanelPosition.Half, state.panelPosition)
        assertTrue(portraitAnchors.expandedOffsetPx < portraitAnchors.halfOffsetPx)
        assertTrue(portraitAnchors.halfOffsetPx < portraitAnchors.collapsedOffsetPx)
        assertTrue(landscapeAnchors.expandedOffsetPx < landscapeAnchors.halfOffsetPx)
        assertTrue(landscapeAnchors.halfOffsetPx < landscapeAnchors.collapsedOffsetPx)
    }

    @Test
    fun `panel reaches collapsed only when the sheet settles there`() {
        val state = DocumentViewerState(OcrPanelPositionRetainer())
        state.onEvent(DocumentViewerEvent.ShowOcr)
        assertEquals(OcrPanelPosition.Half, state.panelPosition)

        // A fling whose target is Collapsed must not flip route state until the
        // sheet has actually settled; settlePanelAt is the only path that does.
        state.settlePanelAt(OcrPanelPosition.Collapsed)

        assertEquals(OcrPanelPosition.Collapsed, state.panelPosition)
        assertTrue(!state.handlesOcrBack)
    }

    @Test
    fun `collapsed dock is inert while the sheet is still transitioning to collapsed`() {
        // Mid drag/fling toward Collapsed: settled position is still Half.
        assertTrue(
            !isCollapsedOcrDockInteractive(
                position = OcrPanelPosition.Half,
                currentValue = OcrPanelPosition.Collapsed,
                targetValue = OcrPanelPosition.Collapsed,
                isPredictiveBackInProgress = false
            )
        )
        assertTrue(
            isOcrSheetMounted(
                position = OcrPanelPosition.Half,
                currentValue = OcrPanelPosition.Collapsed,
                targetValue = OcrPanelPosition.Collapsed,
                isPredictiveBackInProgress = false
            )
        )
    }

    @Test
    fun `collapsed dock becomes interactive only once fully settled at collapsed`() {
        assertTrue(
            isCollapsedOcrDockInteractive(
                position = OcrPanelPosition.Collapsed,
                currentValue = OcrPanelPosition.Collapsed,
                targetValue = OcrPanelPosition.Collapsed,
                isPredictiveBackInProgress = false
            )
        )
        // Predictive back in progress keeps the dock inert even at collapsed.
        assertTrue(
            !isCollapsedOcrDockInteractive(
                position = OcrPanelPosition.Collapsed,
                currentValue = OcrPanelPosition.Collapsed,
                targetValue = OcrPanelPosition.Collapsed,
                isPredictiveBackInProgress = true
            )
        )
    }

    @Test
    fun `sheet and collapsed dock are never both interactive`() {
        val positions = OcrPanelPosition.entries
        for (position in positions) {
            for (current in positions) {
                for (target in positions) {
                    for (predictiveBack in listOf(false, true)) {
                        val mounted = isOcrSheetMounted(position, current, target, predictiveBack)
                        val dock = isCollapsedOcrDockInteractive(position, current, target, predictiveBack)
                        assertTrue(
                            "Exactly one OCR hit target must be active " +
                                "(position=$position current=$current target=$target predictiveBack=$predictiveBack)",
                            mounted != dock
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `collapsed OCR dock opens by click before drag becomes available`() {
        assertTrue(
            !isOcrPanelDragEnabled(
                position = OcrPanelPosition.Collapsed,
                currentValue = OcrPanelPosition.Collapsed,
                targetValue = OcrPanelPosition.Collapsed,
                isPredictiveBackInProgress = false
            )
        )
        assertTrue(
            isOcrPanelDragEnabled(
                position = OcrPanelPosition.Half,
                currentValue = OcrPanelPosition.Half,
                targetValue = OcrPanelPosition.Half,
                isPredictiveBackInProgress = false
            )
        )
        assertTrue(
            isOcrPanelDragEnabled(
                position = OcrPanelPosition.Collapsed,
                currentValue = OcrPanelPosition.Half,
                targetValue = OcrPanelPosition.Collapsed,
                isPredictiveBackInProgress = false
            )
        )
        assertTrue(
            !isOcrPanelDragEnabled(
                position = OcrPanelPosition.Half,
                currentValue = OcrPanelPosition.Half,
                targetValue = OcrPanelPosition.Half,
                isPredictiveBackInProgress = true
            )
        )
    }

    @Test
    fun `expansion progress spans the travel between the collapsed anchor and the top`() {
        assertEquals(
            0f,
            ocrPanelExpansionProgress(collapsedOffsetPx = 800f, renderedOffsetPx = 800f),
            0f
        )
        assertEquals(
            0.5f,
            ocrPanelExpansionProgress(collapsedOffsetPx = 800f, renderedOffsetPx = 400f),
            0f
        )
        assertEquals(
            1f,
            ocrPanelExpansionProgress(collapsedOffsetPx = 800f, renderedOffsetPx = 0f),
            0f
        )
    }

    @Test
    fun `expansion progress clamps an overshooting offset and a zero-travel anchor`() {
        assertEquals(
            1f,
            ocrPanelExpansionProgress(collapsedOffsetPx = 800f, renderedOffsetPx = -120f),
            0f
        )
        assertEquals(
            0f,
            ocrPanelExpansionProgress(collapsedOffsetPx = 800f, renderedOffsetPx = 900f),
            0f
        )
        assertEquals(
            1f,
            ocrPanelExpansionProgress(collapsedOffsetPx = 0f, renderedOffsetPx = 0f),
            0f
        )
    }
}
