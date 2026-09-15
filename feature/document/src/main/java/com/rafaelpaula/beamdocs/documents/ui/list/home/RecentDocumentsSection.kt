package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
            Column(verticalArrangement = Arrangement.spacedBy(layout.cardSpacing)) {
                data.items.forEach { item ->
                    key(item.key) {
                        RecentDocumentsRow(item = item, data = data, layout = layout, callbacks = callbacks)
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
        contentPadding = PaddingValues(bottom = layout.listBottomPadding),
        verticalArrangement = Arrangement.spacedBy(layout.cardSpacing)
    ) {
        items(
            items = data.items,
            key = DocumentListItem::key,
            contentType = { item -> item is DocumentListItem.Header }
        ) { item ->
            RecentDocumentsRow(item = item, data = data, layout = layout, callbacks = callbacks)
        }
    }
}

@Composable
private fun RecentDocumentsRow(
    item: DocumentListItem,
    data: RecentDocumentsData,
    layout: RecentDocumentsLayout,
    callbacks: HomeDashboardCallbacks
) {
    when (item) {
        is DocumentListItem.Header -> DocumentListGroupHeader(header = item)
        is DocumentListItem.Document -> RecentDocumentCard(
            document = item.document,
            data = data,
            metrics = layout.metrics,
            callbacks = callbacks
        )
    }
}

@Composable
private fun RecentDocumentCard(
    document: DocumentUiModel,
    data: RecentDocumentsData,
    metrics: DocumentCardMetrics,
    callbacks: HomeDashboardCallbacks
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
        modifier = Modifier.testTag(DocumentListTestTags.HomeRecentCard)
    )
}
