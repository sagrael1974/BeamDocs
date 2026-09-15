package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentListGroupHeader
import com.rafaelpaula.beamdocs.documents.ui.list.components.spacing
import com.rafaelpaula.beamdocs.documents.ui.list.documentListGapBefore
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardSelection
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard

@Composable
internal fun RecentDocumentsSection(
    data: RecentDocumentsData,
    layout: RecentDocumentsLayout,
    showViewAll: Boolean,
    callbacks: HomeDashboardCallbacks,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        BeamSectionHeader(
            title = stringResource(R.string.recent_documents),
            actionText = stringResource(R.string.view_all).takeIf { showViewAll },
            onActionClick = callbacks.onViewAllDocumentsClick,
            showActionChevron = true
        )
        Spacer(Modifier.height(BeamUi.space12))
        if (layout.fillAvailableHeight || layout.listMaxHeight != null) {
            RecentDocumentsList(data = data, layout = layout, callbacks = callbacks)
        } else {
            Column {
                data.items.forEachIndexed { index, item ->
                    key(item.key) {
                        RecentDocumentsRow(
                            item = item,
                            previous = data.items.getOrNull(index - 1),
                            data = data,
                            layout = layout,
                            callbacks = callbacks
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.RecentDocumentsList(
    data: RecentDocumentsData,
    layout: RecentDocumentsLayout,
    callbacks: HomeDashboardCallbacks
) {
    LazyColumn(
        modifier = if (layout.fillAvailableHeight) {
            Modifier.weight(1f)
        } else {
            Modifier.heightIn(max = requireNotNull(layout.listMaxHeight))
        },
        contentPadding = PaddingValues(bottom = layout.listBottomPadding)
    ) {
        itemsIndexed(
            items = data.items,
            key = { _, item -> item.key },
            contentType = { _, item -> item is DocumentListItem.Header }
        ) { index, item ->
            RecentDocumentsRow(
                item = item,
                previous = data.items.getOrNull(index - 1),
                data = data,
                layout = layout,
                callbacks = callbacks
            )
        }
    }
}

@Composable
private fun RecentDocumentsRow(
    item: DocumentListItem,
    previous: DocumentListItem?,
    data: RecentDocumentsData,
    layout: RecentDocumentsLayout,
    callbacks: HomeDashboardCallbacks
) {
    val gapModifier = Modifier.padding(top = documentListGapBefore(previous, item).spacing)
    when (item) {
        is DocumentListItem.Header -> DocumentListGroupHeader(header = item, modifier = gapModifier)
        is DocumentListItem.Document -> RecentDocumentCard(
            document = item.document,
            data = data,
            metrics = layout.metrics,
            callbacks = callbacks,
            modifier = gapModifier
        )
    }
}

@Composable
private fun RecentDocumentCard(
    document: DocumentUiModel,
    data: RecentDocumentsData,
    metrics: DocumentCardMetrics,
    callbacks: HomeDashboardCallbacks,
    modifier: Modifier = Modifier
) {
    val selectionActive = data.selectedIds.isNotEmpty()
    HomeDocumentCard(
        document = document,
        callbacks = DocumentCardCallbacks(
            onClick = {
                if (selectionActive) {
                    callbacks.onDocumentLongClick(document)
                } else {
                    callbacks.onDocumentClick(document)
                }
            },
            onLongClick = { callbacks.onDocumentLongClick(document) },
            onAction = callbacks.onDocumentMenuAction,
            onMenuExpandedChange = callbacks.onDocumentMenuExpandedChange,
            onPressStart = { callbacks.onDocumentPressStart(document) },
            thumbnails = callbacks.thumbnails
        ),
        metrics = metrics,
        selection = DocumentCardSelection(
            isSelected = document.id in data.selectedIds,
            isSelectionMode = selectionActive
        ),
        reminder = data.remindersByDocumentId[document.id],
        modifier = modifier.testTag(DocumentListTestTags.HomeRecentCard)
    )
}
