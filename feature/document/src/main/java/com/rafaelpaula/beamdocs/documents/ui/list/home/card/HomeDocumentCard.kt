package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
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
    Box(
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
            verticalAlignment = Alignment.CenterVertically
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
            DocumentCardTextColumn(
                document = document,
                reminder = reminder,
                isLargeFontScale = policy.isLargeFontScale,
                useLargeTextRows = policy.useLargeTextRows,
                minHeight = metrics.stableThumbnailSize,
                presentation = presentation,
                modifier = Modifier.weight(1f)
            )
            DocumentTrailingSlot(
                document = document,
                reminder = reminder,
                selectionActive = isSelectionMode,
                presentation = presentation,
                onAction = callbacks.onAction,
                onMenuExpandedChange = callbacks.onMenuExpandedChange
            )
        }
    }
}

@Composable
private fun DocumentCardTextColumn(
    document: DocumentUiModel,
    reminder: DocumentReminderUiModel?,
    isLargeFontScale: Boolean,
    useLargeTextRows: Boolean,
    minHeight: Dp,
    presentation: DocumentCardPresentation,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.heightIn(min = minHeight),
        verticalArrangement = Arrangement.spacedBy(
            space = if (useLargeTextRows) BeamUi.space8 else BeamUi.space6,
            alignment = Alignment.CenterVertically
        )
    ) {
        Text(
            text = document.listTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (isLargeFontScale) 2 else 1,
            overflow = if (isLargeFontScale) TextOverflow.Ellipsis else TextOverflow.MiddleEllipsis
        )
        DocumentDateAndPageRow(
            formattedDate = document.formattedDocumentDate ?: document.formattedDate,
            isDocumentDate = document.formattedDocumentDate != null,
            pageCount = document.pageCount,
            allowDateWrap = useLargeTextRows
        )
        DocumentMetadataIndicators(
            folderName = document.folderName ?: stringResource(R.string.unfiled_documents),
            isUnfiled = document.folderId == null,
            unfiledNeedsAttention = document.isUnfiledAttentionState(),
            reminder = reminder,
            isFavorite = document.isFavorite && presentation.showsFavoriteMarker,
            isSignedCopy = document.isSignedCopy,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
