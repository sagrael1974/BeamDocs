package com.rafaelpaula.beamdocs.documents.ui.list.components

import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatch
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListData
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGap
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsFilterBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListLayout
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.clearDocumentListFilters
import com.rafaelpaula.beamdocs.documents.ui.list.documentListGapBefore
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardSelection
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentCardPresentationForList
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DocumentsList(
    data: DocumentListData,
    selectedIds: Set<Long>,
    filters: DocumentsFilterBinding,
    layout: DocumentsListLayout,
    callbacks: DocumentsListCallbacks,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel> = emptyMap(),
    presentation: DocumentsListPresentation = DocumentsListPresentation(),
    modifier: Modifier = Modifier
) {
    presentation.interior?.let { interior ->
        ReportFolderHeroOnScreen(
            listState = layout.listState,
            heroInList = data.documents.isNotEmpty(),
            onChanged = interior.onHeroOnScreenChanged
        )
    }
    if (data.documents.isEmpty()) {
        DocumentsListEmpty(filters, layout, callbacks.onAction, presentation.interior, modifier)
        return
    }

    val cards = DocumentListCards(
        selectedIds = selectedIds,
        callbacks = callbacks,
        remindersByDocumentId = remindersByDocumentId,
        card = documentCardPresentationForList(presentation.card, filters.currentFilter, filters.documentListFilter),
        searchMatches = data.searchMatches
    )

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = layout.listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag(DocumentListTestTags.List),
            contentPadding = PaddingValues(
                start = layout.horizontalContentPadding,
                top = BeamUi.space8,
                end = layout.horizontalContentPadding,
                bottom = layout.bottomContentPadding
            )
        ) {
            presentation.interior?.let { interior ->
                item(key = FolderInteriorHeroKey, contentType = FolderInteriorHeroKey) {
                    FolderInteriorHero(interior = interior)
                }
                item(key = FolderInteriorHeadingKey, contentType = FolderInteriorHeadingKey) {
                    FolderInteriorHeading(interior = interior, modifier = Modifier.padding(top = BeamUi.space16, bottom = BeamUi.space12))
                }
            }
            documentListItems(data.items, cards)

            if (data.documents.isNotEmpty() && presentation.showNextStepHint) {
                item {
                    OrganizationHint(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = BeamUi.space12)
                            .padding(horizontal = BeamUi.space4, vertical = BeamUi.space16)
                    )
                }
            }

            ocrSearchHintItem(data.documents)
        }
    }
}

/**
 * The empty list. A list scoped to one folder keeps its hero (S3-B3c): an empty folder shows
 * [FolderEmptyState], an empty `Bez folderu` its own sentence of [FilteredEmptyState] under the
 * neutral hero. [emptyListOffersReset] is asked once: its answer decides both links and the pill,
 * with inline Search open or closed, and every way out calls the one [clearDocumentListFilters].
 */
@Composable
private fun DocumentsListEmpty(
    filters: DocumentsFilterBinding,
    layout: DocumentsListLayout,
    onAction: (DocumentsAction) -> Unit,
    interior: FolderInterior?,
    modifier: Modifier
) {
    val onResetFilters: (() -> Unit)? = if (emptyListOffersReset(filters.documentListFilter)) {
        { clearDocumentListFilters(onAction) }
    } else {
        null
    }
    val filteredEmptyState = @Composable { stateModifier: Modifier ->
        FilteredEmptyState(
            query = filters.searchQuery,
            documentListFilter = filters.documentListFilter,
            currentFilter = filters.currentFilter,
            quickFilter = filters.quickFilter,
            hasActiveViewFilter = filters.hasActiveViewFilter,
            onClearSearch = { onAction(DocumentsAction.SearchQueryChanged("")) },
            onResetFilters = onResetFilters,
            modifier = stateModifier
        )
    }
    if (interior != null) {
        FolderInteriorEmptyContent(
            interior = interior,
            horizontalPadding = layout.horizontalContentPadding,
            bottomPadding = layout.bottomContentPadding,
            modifier = modifier
        ) {
            if (filters.currentFilter is FolderFilter.Folder && filters.searchQuery.isBlank()) {
                FolderEmptyState(onViewAll = onResetFilters)
            } else {
                filteredEmptyState(Modifier)
            }
        }
        return
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = layout.bottomContentPadding),
        contentAlignment = Alignment.Center
    ) {
        filteredEmptyState(Modifier.padding(horizontal = layout.horizontalContentPadding + BeamUi.space12))
    }
}

private const val FolderInteriorHeroKey = "folder_interior_hero"
private const val FolderInteriorHeadingKey = "folder_interior_heading"

/** What every card of [DocumentsList] shares, so every prepared list row emits cards consistently. */
private class DocumentListCards(
    val selectedIds: Set<Long>,
    val callbacks: DocumentsListCallbacks,
    val remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    val card: DocumentCardPresentation,
    val searchMatches: Map<Long, DocumentSearchMatch>
)

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.documentListItems(items: List<DocumentListItem>, cards: DocumentListCards) {
    val selectedIds = cards.selectedIds
    val callbacks = cards.callbacks
    val onAction = callbacks.onAction
    itemsIndexed(
        items = items,
        key = { _, item -> item.key },
        contentType = { _, item -> item is DocumentListItem.Header }
    ) { index, item ->
        val gapKind = documentListGapBefore(items.getOrNull(index - 1), item)
        val gap = gapKind.spacing
        if (item is DocumentListItem.Header) {
            DocumentListGroupHeader(
                header = item,
                modifier = Modifier
                    .animateItem()
                    .padding(top = gap)
            )
            return@itemsIndexed
        }
        val doc = (item as DocumentListItem.Document).document
        HomeDocumentCard(
            document = doc,
            callbacks = selectableDocumentCardCallbacks(doc, selectedIds, callbacks),
            status = DocumentCardStatus(
                reminder = cards.remindersByDocumentId[doc.id],
                searchMatch = cards.searchMatches[doc.id]
            ),
            selection = documentCardSelectionOf(doc, selectedIds),
            presentation = cards.card,
            showSeparatorAbove = gapKind == DocumentListGap.BetweenRows,
            modifier = Modifier
                .testTag(DocumentListTestTags.card(doc.id))
                .animateItem()
                .padding(top = gap)
        )
    }
}

/**
 * The one tap rule of a selectable document card (a list or Start's search overlay): a tap toggles
 * the selection while any document is selected and opens the document otherwise; a long press toggles.
 */
internal fun selectableDocumentCardCallbacks(
    document: DocumentUiModel,
    selectedIds: Set<Long>,
    callbacks: DocumentsListCallbacks
): DocumentCardCallbacks {
    val onAction = callbacks.onAction
    return DocumentCardCallbacks(
        onClick = {
            if (selectedIds.isNotEmpty()) {
                onAction(DocumentsAction.ToggleSelection(document.id))
            } else {
                onAction(DocumentsAction.DocumentClick(document))
            }
        },
        onLongClick = { onAction(DocumentsAction.ToggleSelection(document.id)) },
        onAction = onAction,
        onMenuExpandedChange = callbacks.onDocumentMenuExpandedChange,
        onPressStart = { callbacks.onDocumentPressStart(document) },
        thumbnails = callbacks.thumbnails
    )
}

internal fun documentCardSelectionOf(document: DocumentUiModel, selectedIds: Set<Long>): DocumentCardSelection =
    DocumentCardSelection(isSelected = document.id in selectedIds, isSelectionMode = selectedIds.isNotEmpty())

/** The line under a list or search result while a listed document still waits for its recognised text. */
internal fun LazyListScope.ocrSearchHintItem(documents: List<DocumentUiModel>) {
    if (documents.none { it.ocrStatus == OcrStatus.PENDING || it.ocrStatus == OcrStatus.PROCESSING }) return
    item(key = "ocr-search-hint") {
        Text(
            text = stringResource(R.string.ocr_search_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = BeamUi.space12)
                .padding(horizontal = BeamUi.space4, vertical = BeamUi.space8),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun OrganizationHint(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val reducedMotionEnabled = rememberBeamReducedMotionEnabled()
    val iconAlpha = if (reducedMotionEnabled) {
        1f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "folder_hint")
        val animatedIconAlpha by infiniteTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = BeamMotion.durationAmbientHintPulse,
                    easing = BeamMotion.easingStandard
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "folder_hint_alpha"
        )
        animatedIconAlpha
    }

    Surface(
        modifier = modifier,
        color = palette.surfaceMuted,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft),
        shape = RoundedCornerShape(BeamRadius.md)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = BeamIcons.FolderPlus,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(BeamUi.iconMd)
                    .graphicsLayer(alpha = iconAlpha)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Column {
                Text(
                    text = stringResource(R.string.home_folder_hint_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(BeamUi.space4))
                Text(
                    text = stringResource(R.string.home_next_step_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}
