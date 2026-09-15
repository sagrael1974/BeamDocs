package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.components.PremiumContentCard
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

@Composable
internal fun HomeDocumentCard(
    document: DocumentUiModel,
    callbacks: DocumentCardCallbacks,
    metrics: DocumentCardMetrics = DocumentCardMetrics(),
    selection: DocumentCardSelection = DocumentCardSelection(),
    reminder: DocumentReminderUiModel? = null,
    presentation: DocumentCardPresentation = DocumentCardPresentation.Standard,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(document.id, document.thumbnailRef, document.thumbnailUri) {
        callbacks.thumbnails.onRequest(document.id, document.thumbnailRef)
    }
    PremiumContentCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = metrics.outerMinHeight),
        selected = selection.isSelected
    ) {
        HomeDocumentRow(
            document = document,
            callbacks = callbacks,
            metrics = metrics,
            selection = selection,
            reminder = reminder,
            presentation = presentation
        )
    }
}

/**
 * One saved document: the top-aligned thumbnail, the name with its star and the folder/page line,
 * the menu in the top corner, and under all of them the status region when there is one.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeDocumentRow(
    document: DocumentUiModel,
    callbacks: DocumentCardCallbacks,
    metrics: DocumentCardMetrics = DocumentCardMetrics(),
    selection: DocumentCardSelection = DocumentCardSelection(),
    reminder: DocumentReminderUiModel? = null,
    presentation: DocumentCardPresentation = DocumentCardPresentation.Standard
) {
    val policy = BeamUi.adaptivePolicyFor(
        width = Dp.Unspecified,
        fontScale = LocalDensity.current.fontScale
    )
    val isSelectionMode = selection.isSelectionMode
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(
                min = if (policy.useLargeTextRows) {
                    BeamUi.largeTextRowMinHeight
                } else {
                    BeamUi.documentRowMinHeight
                }
            )
            .semantics {
                selected = selection.isSelected
            }
            .pointerInput(document.id, isSelectionMode) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (!isSelectionMode) {
                        callbacks.onPressStart()
                    }
                }
            }
            .combinedClickable(onClick = callbacks.onClick, onLongClick = callbacks.onLongClick)
            .padding(horizontal = BeamUi.space16, vertical = metrics.verticalPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            DocumentCardThumbnail(
                document = document,
                isSelected = selection.isSelected,
                size = metrics.stableThumbnailSize,
                onThumbnailLoadFailed = {
                    document.thumbnailRef?.let { ref ->
                        callbacks.thumbnails.onLoadFailed(document.id, ref)
                    }
                }
            )
            Spacer(Modifier.width(BeamUi.space12))
            DocumentCardHeadline(
                document = document,
                showFavoriteMarker = document.isFavorite && presentation.showsFavoriteMarker,
                modifier = Modifier.weight(1f)
            )
            // The 48 dp target starts at the card edge, so the icon sits level with the first name line.
            DocumentTrailingSlot(
                document = document,
                reminder = reminder,
                selectionActive = isSelectionMode,
                presentation = presentation,
                onAction = callbacks.onAction,
                onMenuExpandedChange = callbacks.onMenuExpandedChange,
                modifier = Modifier.offset(y = -metrics.verticalPadding)
            )
        }
        DocumentCardStatusRegion(
            reminder = reminder,
            isSignedCopy = document.isSignedCopy
        )
    }
}
