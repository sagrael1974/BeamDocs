package com.rafaelpaula.beamdocs.documents.ui.viewer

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
}
