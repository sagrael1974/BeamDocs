package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatch
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeCard
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentCard
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentRowStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.DocumentMarkerPosition
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardDate
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/**
 * One saved document. Under a row style it is a row on the page background: no container at rest, a
 * tonal fill when selected, and - when [showSeparatorAbove] - the hairline to the row above, from the
 * text column. Under a card style it is a container with an outline, and [showSeparatorAbove] is the
 * gap to the card above instead. The design decides which ([BeamDocumentRowStyle]).
 */
@Composable
internal fun HomeDocumentCard(
    document: DocumentUiModel,
    callbacks: DocumentCardCallbacks,
    metrics: DocumentCardMetrics = DocumentCardMetrics(),
    selection: DocumentCardSelection = DocumentCardSelection(),
    reminder: DocumentReminderUiModel? = null,
    presentation: DocumentCardPresentation = DocumentCardPresentation.Standard,
    showSeparatorAbove: Boolean = false,
    modifier: Modifier = Modifier
) {
    HomeDocumentCard(
        document = document,
        callbacks = callbacks,
        status = DocumentCardStatus(reminder = reminder),
        metrics = metrics,
        selection = selection,
        presentation = presentation,
        showSeparatorAbove = showSeparatorAbove,
        modifier = modifier
    )
}

/** As above, with the card's [status]: a flat search result forwards its date here. */
@Composable
internal fun HomeDocumentCard(
    document: DocumentUiModel,
    callbacks: DocumentCardCallbacks,
    status: DocumentCardStatus,
    metrics: DocumentCardMetrics = DocumentCardMetrics(),
    selection: DocumentCardSelection = DocumentCardSelection(),
    presentation: DocumentCardPresentation = DocumentCardPresentation.Standard,
    showSeparatorAbove: Boolean = false,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(document.id, document.thumbnailRef, document.thumbnailUri) {
        callbacks.thumbnails.onRequest(document.id, document.thumbnailRef)
    }
    callbacks.thumbnails.startup?.let { startup ->
        SideEffect { startup.card(document.id, document.thumbnailRef, document.thumbnailUri) }
    }
    StartupProbeCard(
        key = document.id,
        hasThumbnail = document.thumbnailRef != null || document.thumbnailUri != null,
        thumbnailUri = document.thumbnailUri
    )
    val palette = BeamColors.current
    val style = BeamDocumentRowStyle.current()
    val shape = RoundedCornerShape(if (style.isCard) BeamDocumentCard.radius else BeamUi.documentCardRadius)
    Column(modifier = modifier.fillMaxWidth()) {
        if (showSeparatorAbove) {
            if (style.isCard) {
                Spacer(Modifier.height(style.gap))
            } else {
                HorizontalDivider(
                    modifier = Modifier.padding(start = documentRowTextStart(metrics.stableThumbnailSize)),
                    thickness = BeamUi.borderHairline,
                    color = palette.borderSoft
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = metrics.outerMinHeight(style))
                .clip(shape)
                .then(if (style.isCard) Modifier.background(palette.surface) else Modifier)
                .background(
                    if (selection.isSelected) BeamStateLayer.current.selectedContainerSoft else Color.Transparent
                )
                .then(
                    if (style.isCard) Modifier.border(BeamUi.borderThin, palette.borderSoft, shape) else Modifier
                )
        ) {
            CompositionLocalProvider(LocalContentColor provides palette.text) {
                HomeDocumentRow(
                    document = document,
                    callbacks = callbacks,
                    metrics = metrics,
                    selection = selection,
                    reminder = status.reminder,
                    presentation = presentation,
                    date = status.date,
                    searchMatch = status.searchMatch
                )
            }
        }
    }
}

/**
 * Where a row's text column starts, and so where the separator between two rows starts. The
 * thumbnail sits flush with the list's page margin; only the end keeps a row padding.
 */
internal fun documentRowTextStart(thumbnailSize: Dp): Dp = thumbnailSize + BeamUi.space12

/**
 * One saved document. A row: the top-aligned thumbnail with its corner badges, flush with the row
 * start, the text column with the name, the folder/page line and the statuses, and the menu centred
 * on the thumbnail. A card: the tray, the text column, then the favorite star and the menu at the row
 * end, all vertically centred.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeDocumentRow(
    document: DocumentUiModel,
    callbacks: DocumentCardCallbacks,
    metrics: DocumentCardMetrics = DocumentCardMetrics(),
    selection: DocumentCardSelection = DocumentCardSelection(),
    reminder: DocumentReminderUiModel? = null,
    presentation: DocumentCardPresentation = DocumentCardPresentation.Standard,
    date: DocumentCardDate? = null,
    searchMatch: DocumentSearchMatch? = null
) {
    val style = BeamDocumentRowStyle.current()
    val isCard = style.isCard
    val policy = BeamUi.adaptivePolicyFor(
        width = Dp.Unspecified,
        fontScale = LocalDensity.current.fontScale
    )
    val isSelectionMode = selection.isSelectionMode
    val showStar = document.isFavorite && presentation.showsFavoriteMarker
    val starAtEnd = showStar && style.markerPosition == DocumentMarkerPosition.RowEnd
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isCard) Modifier else Modifier.heightIn(min = rowMinHeight(policy.useLargeTextRows)))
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
            .then(
                if (isCard) {
                    Modifier.padding(
                        start = BeamDocumentCard.paddingStart,
                        top = BeamDocumentCard.paddingTop,
                        end = BeamDocumentCard.paddingEnd,
                        bottom = BeamDocumentCard.paddingBottom
                    )
                } else {
                    Modifier.padding(
                        end = BeamUi.space12,
                        top = metrics.verticalPadding,
                        bottom = metrics.verticalPadding
                    )
                }
            ),
        verticalAlignment = if (isCard) Alignment.CenterVertically else Alignment.Top
    ) {
        DocumentCardThumbnail(
            document = document,
            isSelected = selection.isSelected,
            size = metrics.stableThumbnailSize,
            onThumbnailLoadFailed = {
                document.thumbnailRef?.let { ref ->
                    callbacks.thumbnails.onLoadFailed(document.id, ref)
                }
            },
            onThumbnailSettled = callbacks.thumbnails.startup?.let { startup ->
                { document.thumbnailUri?.let(startup::imageSettled) }
            }
        )
        Spacer(Modifier.width(if (isCard) BeamDocumentCard.textGap else BeamUi.space12))
        DocumentCardHeadline(
            document = document,
            reminder = reminder,
            showFavoriteMarker = showStar && !starAtEnd,
            presentation = presentation,
            date = date,
            searchMatch = searchMatch,
            modifier = Modifier.weight(1f)
        )
        if (starAtEnd) {
            DocumentFavoriteStar(size = BeamDocumentCard.star)
            Spacer(Modifier.width(BeamDocumentCard.starGap))
        }
        DocumentTrailingSlot(
            document = document,
            reminder = reminder,
            selectionActive = isSelectionMode,
            presentation = presentation,
            onAction = callbacks.onAction,
            onMenuExpandedChange = callbacks.onMenuExpandedChange,
            modifier = if (isCard) {
                Modifier
            } else {
                Modifier.padding(top = documentCardMenuTopInset(metrics.stableThumbnailSize))
            }
        )
    }
}

private fun rowMinHeight(largeText: Boolean): Dp =
    if (largeText) BeamUi.largeTextRowMinHeight else BeamUi.documentRowMinHeight
