package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The shape a saved document takes in a list. */
enum class DocumentRowContainer { Row, Card }

/** The slot a document's thumbnail sits in. */
enum class DocumentThumbnailSlot { Square, Tray }

/** Where a favorite document's star stands. */
enum class DocumentMarkerPosition { AfterMeta, RowEnd }

/**
 * How a saved document is drawn by design: a row on the page (Quiet Professional) or a card (Redesign
 * B). The look is decided here, from the design the theme provides, and never at a call site: the
 * variants have no public constructor and no composition local carries them, so no screen can pick
 * one. Components read [current].
 */
@Immutable
class BeamDocumentRowStyle internal constructor(
    val container: DocumentRowContainer,
    val thumbnailSlot: DocumentThumbnailSlot,
    /** The container's own minimum height; null leaves the row to its thumbnail and padding. */
    val minHeight: Dp?,
    /** Space between two documents of one group. */
    val gap: Dp,
    val markerPosition: DocumentMarkerPosition,
    /** How far a list heading's text starts inside the documents' start edge. */
    val headingInset: Dp
) {
    val isCard: Boolean get() = container == DocumentRowContainer.Card

    companion object {
        internal val Row = BeamDocumentRowStyle(
            container = DocumentRowContainer.Row,
            thumbnailSlot = DocumentThumbnailSlot.Square,
            minHeight = null,
            gap = 0.dp,
            markerPosition = DocumentMarkerPosition.AfterMeta,
            headingInset = 0.dp
        )

        internal val Card = BeamDocumentRowStyle(
            container = DocumentRowContainer.Card,
            thumbnailSlot = DocumentThumbnailSlot.Tray,
            minHeight = BeamDocumentCard.minHeight,
            gap = BeamDocumentCard.gap,
            markerPosition = DocumentMarkerPosition.RowEnd,
            headingInset = BeamRootControls.pageTextInset
        )

        /** The style of the design provided here. */
        @Composable
        @ReadOnlyComposable
        fun current(): BeamDocumentRowStyle = currentDocumentRowStyle()
    }
}
