package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionActionPresentation
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGap
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentListGroupHeader
import com.rafaelpaula.beamdocs.documents.ui.list.components.spacing
import com.rafaelpaula.beamdocs.documents.ui.list.documentListGapBefore
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardSelection
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard

internal fun LazyListScope.recentDocumentsSectionItems(
    data: RecentDocumentsData,
    titleExtraInset: Dp,
    showViewAll: Boolean,
    callbacks: HomeDashboardCallbacks
) {
    item(key = "home-recent-documents-heading") {
        // The title lines up with the Start title (D1); the link keeps the 48 dp target at the edge.
        BeamSectionHeader(
            title = stringResource(R.string.recent_documents),
            actionText = stringResource(R.string.home_view_all_short).takeIf { showViewAll },
            onActionClick = callbacks.onViewAllDocumentsClick,
            titleStyle = MaterialTheme.typography.headlineSmall,
            titleColor = BeamColors.current.textPrimary,
            actionPresentation = BeamSectionActionPresentation.Button,
            modifier = Modifier.padding(start = titleExtraInset, top = BeamUi.space20)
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
        // Start lists the whole library: its cards name their folder.
        presentation = DocumentCardPresentation.Standard,
        showSeparatorAbove = showSeparatorAbove,
        modifier = modifier.testTag(DocumentListTestTags.HomeRecentCard)
    )
}
