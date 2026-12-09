package com.rafaelpaula.beamdocs.documents.ui.list.components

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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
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
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsFilterBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListLayout
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.documentListGapBefore
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardSelection
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentCardPresentationForList
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

internal enum class DocumentListEmptyStateKind {
    SearchResults,
    Folder,
    Default
}

internal fun documentListEmptyStateKind(
    query: String,
    currentFilter: FolderFilter
): DocumentListEmptyStateKind =
    when {
        query.isNotBlank() -> DocumentListEmptyStateKind.SearchResults
        currentFilter is FolderFilter.Folder -> DocumentListEmptyStateKind.Folder
        else -> DocumentListEmptyStateKind.Default
    }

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
    val onAction = callbacks.onAction
    if (data.documents.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(bottom = layout.bottomContentPadding),
            contentAlignment = Alignment.Center
        ) {
            FilteredEmptyState(
                query = filters.searchQuery,
                documentListFilter = filters.documentListFilter,
                currentFilter = filters.currentFilter,
                quickFilter = filters.quickFilter,
                hasActiveViewFilter = filters.hasActiveViewFilter,
                onClearSearch = { onAction(DocumentsAction.SearchQueryChanged("")) },
                onResetFilters = {
                    onAction(DocumentsAction.SearchQueryChanged(""))
                    onAction(DocumentsAction.SetFilter(FolderFilter.All))
                    onAction(DocumentsAction.SetCategoryFilter(null))
                    onAction(DocumentsAction.SetQuickFilter(null))
                },
                modifier = Modifier.padding(
                    horizontal = layout.horizontalContentPadding + BeamUi.space12
                )
            )
        }
        return
    }

    val cards = DocumentListCards(
        selectedIds = selectedIds,
        callbacks = callbacks,
        remindersByDocumentId = remindersByDocumentId,
        card = documentCardPresentationForList(presentation.card, filters.currentFilter, filters.documentListFilter)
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

            val isProcessingAny = data.documents.any {
                it.ocrStatus == OcrStatus.PENDING || it.ocrStatus == OcrStatus.PROCESSING
            }
            if (isProcessingAny) {
                item {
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
        }
    }
}

/** What every card of [DocumentsList] shares, so every prepared list row emits cards consistently. */
private class DocumentListCards(
    val selectedIds: Set<Long>,
    val callbacks: DocumentsListCallbacks,
    val remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    val card: DocumentCardPresentation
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
        val isSelected = selectedIds.contains(doc.id)
        HomeDocumentCard(
            document = doc,
            callbacks = DocumentCardCallbacks(
                onClick = {
                    if (selectedIds.isNotEmpty()) {
                        onAction(DocumentsAction.ToggleSelection(doc.id))
                    } else {
                        onAction(DocumentsAction.DocumentClick(doc))
                    }
                },
                onLongClick = { onAction(DocumentsAction.ToggleSelection(doc.id)) },
                onAction = onAction,
                onMenuExpandedChange = callbacks.onDocumentMenuExpandedChange,
                onPressStart = { callbacks.onDocumentPressStart(doc) },
                thumbnails = callbacks.thumbnails
            ),
            selection = DocumentCardSelection(
                isSelected = isSelected,
                isSelectionMode = selectedIds.isNotEmpty()
            ),
            reminder = cards.remindersByDocumentId[doc.id],
            presentation = cards.card,
            showSeparatorAbove = gapKind == DocumentListGap.BetweenRows,
            modifier = Modifier
                .testTag(DocumentListTestTags.card(doc.id))
                .animateItem()
                .padding(top = gap)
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

@Composable
internal fun FilteredEmptyState(
    query: String,
    documentListFilter: DocumentListFilter?,
    currentFilter: FolderFilter,
    quickFilter: QuickFilter?,
    hasActiveViewFilter: Boolean,
    onClearSearch: () -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val emptyStateKind = documentListEmptyStateKind(
            query = query,
            currentFilter = currentFilter
        )
        if (emptyStateKind == DocumentListEmptyStateKind.Folder) {
            EmptyStateMotif(icon = BeamIcons.Folder)
        } else {
            Icon(
                imageVector = BeamIcons.Search,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.thumbnailCompact),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
            )
        }
        Spacer(Modifier.height(BeamUi.space16))

        val emptyText = when {
            query.isNotBlank() -> stringResource(R.string.search_empty_for_query, query)
            documentListFilter == DocumentListFilter.ALL -> stringResource(R.string.no_documents_title)
            documentListFilter == DocumentListFilter.RECENT -> stringResource(R.string.empty_recent_documents)
            documentListFilter == DocumentListFilter.UNASSIGNED -> stringResource(R.string.empty_unassigned_documents)
            quickFilter == QuickFilter.Unfiled -> stringResource(R.string.empty_unsorted_documents)
            quickFilter == QuickFilter.Recent -> stringResource(R.string.empty_recent_documents)
            quickFilter == QuickFilter.ThisMonth -> stringResource(R.string.empty_this_month_documents)
            quickFilter == QuickFilter.Receipts -> stringResource(R.string.empty_receipts_documents)
            quickFilter == QuickFilter.Invoices -> stringResource(R.string.empty_invoices_documents)
            currentFilter is FolderFilter.Unfiled -> stringResource(R.string.empty_unsorted_documents)
            currentFilter is FolderFilter.Folder -> stringResource(
                R.string.empty_folder_documents,
                stringResource(R.string.detail_action_move_short)
            )
            else -> stringResource(R.string.filtered_empty_message)
        }

        Text(
            text = emptyText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        val linkColors = ButtonDefaults.textButtonColors(contentColor = BeamColors.current.primaryLabel)
        if (query.isNotBlank()) {
            Spacer(Modifier.height(BeamUi.space16))
            TextButton(onClick = onClearSearch, colors = linkColors) {
                Text(stringResource(R.string.clear_search))
            }
        } else if (emptyStateKind == DocumentListEmptyStateKind.Folder) {
            Spacer(Modifier.height(BeamUi.space16))
            TextButton(onClick = onResetFilters, colors = linkColors) {
                Text(stringResource(R.string.empty_folder_view_all_documents))
            }
        } else if (hasActiveViewFilter) {
            Spacer(Modifier.height(BeamUi.space16))
            TextButton(onClick = onResetFilters, colors = linkColors) {
                Text(stringResource(R.string.view_all))
            }
        }

    }
}
