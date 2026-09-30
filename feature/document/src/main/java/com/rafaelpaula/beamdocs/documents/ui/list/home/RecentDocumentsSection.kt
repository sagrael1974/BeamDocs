package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionActionPresentation
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGap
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

internal fun LazyListScope.recentDocumentsSectionItems(
    data: RecentDocumentsData,
    showViewAll: Boolean,
    callbacks: HomeDashboardCallbacks
) {
    item(key = "home-recent-documents-heading") {
        BeamSectionHeader(
            title = stringResource(R.string.recent_documents),
            actionText = stringResource(R.string.view_all).takeIf { showViewAll },
            onActionClick = callbacks.onViewAllDocumentsClick,
            titleStyle = BeamType.sectionHeader.copy(fontWeight = FontWeight.Medium),
            titleColor = BeamColors.current.textPrimary,
            actionPresentation = BeamSectionActionPresentation.Link,
            modifier = Modifier.padding(top = BeamUi.space12)
        )
    }
    itemsIndexed(
        items = data.items,
        key = { _, item -> item.key },
        contentType = { _, item -> item is DocumentListItem.Header }
    ) { index, item ->
        RecentDocumentsRow(
            item = item,
            previous = data.items.getOrNull(index - 1),
            data = data,
            topPadding = if (index == 0) BeamUi.space12 else 0.dp,
            callbacks = callbacks
        )
    }
}

@Composable
private fun RecentDocumentsRow(
    item: DocumentListItem,
    previous: DocumentListItem?,
    data: RecentDocumentsData,
    topPadding: androidx.compose.ui.unit.Dp,
    callbacks: HomeDashboardCallbacks
) {
    val gap = documentListGapBefore(previous, item)
    val gapModifier = Modifier.padding(top = topPadding + gap.spacing)
    when (item) {
        is DocumentListItem.Header -> DocumentListGroupHeader(header = item, modifier = gapModifier)
        is DocumentListItem.Document -> RecentDocumentCard(
            document = item.document,
            data = data,
            metrics = HomeRecentCardMetrics,
            callbacks = callbacks,
            showSeparatorAbove = gap == DocumentListGap.BetweenRows,
            modifier = gapModifier
        )
    }
}

private val HomeRecentCardMetrics = DocumentCardMetrics(
    thumbnailSize = BeamUi.homeCardThumbnailSize,
    verticalPadding = BeamUi.homeCardVerticalPadding
)

@Composable
private fun RecentDocumentCard(
    document: DocumentUiModel,
    data: RecentDocumentsData,
    metrics: DocumentCardMetrics,
    callbacks: HomeDashboardCallbacks,
    showSeparatorAbove: Boolean,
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
        showSeparatorAbove = showSeparatorAbove,
        modifier = modifier.testTag(DocumentListTestTags.HomeRecentCard)
    )
}
