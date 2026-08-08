package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

@Composable
internal fun RecentDocumentsSection(
    modifier: Modifier = Modifier,
    documents: List<DocumentUiModel>,
    thumbnailSize: Dp = BeamUi.documentCardThumbnailSize,
    cardVerticalPadding: Dp = BeamUi.documentCardVerticalPadding,
    cardSpacing: Dp = BeamUi.space12,
    listMaxHeight: Dp? = null,
    fillAvailableHeight: Boolean = false,
    listBottomPadding: Dp = 0.dp,
    showViewAll: Boolean = documents.size > 3,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel> = emptyMap(),
    onViewAllClick: () -> Unit,
    selectedIds: Set<Long> = emptySet(),
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentPressStart: (DocumentUiModel) -> Unit = {},
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onDocumentMenuExpandedChange: (Long, Boolean) -> Unit = { _, _ -> },
    onRequestThumbnail: (Long, String?) -> Unit
) {
    Column(modifier = modifier) {
        BeamSectionHeader(
            title = stringResource(R.string.recent_documents),
            actionText = stringResource(R.string.view_all).takeIf { showViewAll },
            onActionClick = onViewAllClick,
            showActionChevron = true
        )
        Spacer(Modifier.height(BeamUi.space12))
        if (fillAvailableHeight || listMaxHeight != null) {
            LazyColumn(
                modifier = if (fillAvailableHeight) {
                    Modifier.weight(1f)
                } else {
                    Modifier.heightIn(max = requireNotNull(listMaxHeight))
                },
                contentPadding = PaddingValues(bottom = listBottomPadding),
                verticalArrangement = Arrangement.spacedBy(cardSpacing)
            ) {
                items(
                    items = documents,
                    key = { document -> document.id }
                ) { document ->
                    RecentDocumentCard(
                        document = document,
                        thumbnailSize = thumbnailSize,
                        verticalPadding = cardVerticalPadding,
                        reminder = remindersByDocumentId[document.id],
                        selectedIds = selectedIds,
                        onDocumentClick = onDocumentClick,
                        onDocumentPressStart = onDocumentPressStart,
                        onDocumentLongClick = onDocumentLongClick,
                        onAction = onAction,
                        onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
                        onRequestThumbnail = onRequestThumbnail
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(cardSpacing)) {
                documents.forEach { document ->
                    key(document.id) {
                        RecentDocumentCard(
                            document = document,
                            thumbnailSize = thumbnailSize,
                            verticalPadding = cardVerticalPadding,
                            reminder = remindersByDocumentId[document.id],
                            selectedIds = selectedIds,
                            onDocumentClick = onDocumentClick,
                            onDocumentPressStart = onDocumentPressStart,
                            onDocumentLongClick = onDocumentLongClick,
                            onAction = onAction,
                            onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
                            onRequestThumbnail = onRequestThumbnail
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentDocumentCard(
    document: DocumentUiModel,
    thumbnailSize: Dp,
    verticalPadding: Dp,
    reminder: DocumentReminderUiModel?,
    selectedIds: Set<Long>,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentPressStart: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onDocumentMenuExpandedChange: (Long, Boolean) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    HomeDocumentCard(
        document = document,
        thumbnailSize = thumbnailSize,
        verticalPadding = verticalPadding,
        isSelected = document.id in selectedIds,
        isSelectionMode = selectedIds.isNotEmpty(),
        reminder = reminder,
        onClick = {
            if (selectedIds.isNotEmpty()) {
                onDocumentLongClick(document)
            } else {
                onDocumentClick(document)
            }
        },
        onPressStart = { onDocumentPressStart(document) },
        onLongClick = { onDocumentLongClick(document) },
        onAction = onAction,
        onMenuExpandedChange = { expanded ->
            onDocumentMenuExpandedChange(document.id, expanded)
        },
        onRequestThumbnail = onRequestThumbnail,
        modifier = Modifier.testTag(DocumentListTestTags.HomeRecentCard)
    )
}
