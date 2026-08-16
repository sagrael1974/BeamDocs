package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Immutable
import java.util.Collections

/**
 * Immutable presentation boundary for the document workspace.
 *
 * Navigation supplies the workspace only with a document ID. OCR text and its
 * layout may live in this in-memory UI contract, but must never be copied into
 * navigation arguments or a SavedStateHandle.
 */
@Immutable
data class DocumentViewerUiState(
    val ocr: OcrUiState = OcrUiState.Unavailable,
    val panelPosition: OcrPanelPosition = OcrPanelPosition.Collapsed
)

sealed interface DocumentViewerEvent {
    data object ShowOcr : DocumentViewerEvent
    data object CollapseOcr : DocumentViewerEvent
    data class SetOcrPanelPosition(val position: OcrPanelPosition) : DocumentViewerEvent
    data object RetryOcr : DocumentViewerEvent
}

sealed interface OcrUiState {
    data object Unavailable : OcrUiState
    data object Pending : OcrUiState
    data object Processing : OcrUiState
    data object NoText : OcrUiState
    data object Failed : OcrUiState

    /** OCR payload is in-memory presentation data only. */
    @Immutable
    data class Ready(
        val text: String,
        val layout: OcrLayoutUi? = null
    ) : OcrUiState {
        override fun toString(): String =
            "Ready(textLength=${text.length}, layout=$layout)"
    }
}

enum class OcrPanelPosition {
    Collapsed,
    Half,
    Expanded
}

/**
 * OCR layout stripped of ML Kit and bitmap types before it reaches the viewer.
 */
@Immutable
class OcrLayoutUi(blocks: Collection<OcrLayoutBlockUi>) {
    val blocks: List<OcrLayoutBlockUi> = Collections.unmodifiableList(blocks.toList())

    override fun equals(other: Any?): Boolean =
        other is OcrLayoutUi && blocks == other.blocks

    override fun hashCode(): Int = blocks.hashCode()

    override fun toString(): String = "OcrLayoutUi(blockCount=${blocks.size})"
}

@Immutable
data class OcrLayoutBlockUi(
    val text: String,
    val bounds: NormalizedBoundsUi
) {
    override fun toString(): String =
        "OcrLayoutBlockUi(textLength=${text.length}, bounds=$bounds)"
}

/** Bounds expressed only in the normalized document range 0f..1f. */
@Immutable
data class NormalizedBoundsUi(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    init {
        require(left in 0f..1f) { "left must be normalized" }
        require(top in 0f..1f) { "top must be normalized" }
        require(right in 0f..1f) { "right must be normalized" }
        require(bottom in 0f..1f) { "bottom must be normalized" }
        require(left <= right) { "left must not exceed right" }
        require(top <= bottom) { "top must not exceed bottom" }
    }
}
