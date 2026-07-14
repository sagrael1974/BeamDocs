package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Entry point for the future document workspace. It deliberately accepts PDF
 * content as a slot: [PdfViewerUiState] remains the sole owner of page, zoom
 * and pan state.
 */
@Composable
fun DocumentViewer(
    state: DocumentViewerUiState,
    viewerState: DocumentViewerState,
    content: @Composable () -> Unit
) {
    content()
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

    fun onEvent(event: DocumentViewerEvent) {
        when (event) {
            DocumentViewerEvent.ShowOcr -> updatePanelPosition(OcrPanelPosition.Half)
            DocumentViewerEvent.CollapseOcr -> updatePanelPosition(OcrPanelPosition.Collapsed)
            is DocumentViewerEvent.SetOcrPanelPosition -> updatePanelPosition(event.position)
            DocumentViewerEvent.RetryOcr -> Unit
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
