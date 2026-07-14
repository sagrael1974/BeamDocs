package com.rafaelpaula.beamdocs.documents.ui.viewer

import org.junit.Assert.assertEquals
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

        state.onEvent(DocumentViewerEvent.ShowOcr)
        assertEquals(OcrPanelPosition.Half, state.panelPosition)

        state.onEvent(DocumentViewerEvent.CollapseOcr)
        assertEquals(OcrPanelPosition.Collapsed, state.panelPosition)
    }
}
