package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.MaterialTheme
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction

@Composable
internal fun RecentDocumentsSection(
    documents: List<DocumentUiModel>,
    thumbnailSize: Dp = BeamUi.thumbnailCompact,
    cardSpacing: Dp = BeamUi.space12,
    listMaxHeight: Dp? = null,
    showViewAll: Boolean = documents.size > 3,
    onViewAllClick: () -> Unit,
    selectedIds: Set<Long> = emptySet(),
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onDocumentMenuExpandedChange: (Long, Boolean) -> Unit = { _, _ -> },
    onRequestThumbnail: (Long, String?) -> Unit
) {
    Column {
        BeamSectionHeader(
            title = stringResource(R.string.recent_documents),
            actionText = if (showViewAll) stringResource(R.string.view_all) else null,
            onActionClick = if (showViewAll) onViewAllClick else null,
            titleStyle = MaterialTheme.typography.titleMedium,
            titleFontWeight = FontWeight.SemiBold,
            showActionChevron = true
        )
        Spacer(Modifier.height(BeamUi.space12))
        if (listMaxHeight != null) {
            LazyColumn(
                modifier = Modifier.heightIn(max = listMaxHeight),
                verticalArrangement = Arrangement.spacedBy(cardSpacing)
            ) {
                items(
                    items = documents,
                    key = { document -> document.id }
                ) { document ->
                    RecentDocumentCard(
                        document = document,
                        thumbnailSize = thumbnailSize,
                        selectedIds = selectedIds,
                        onDocumentClick = onDocumentClick,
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
                            selectedIds = selectedIds,
                            onDocumentClick = onDocumentClick,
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
    selectedIds: Set<Long>,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onDocumentMenuExpandedChange: (Long, Boolean) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    HomeDocumentCard(
        document = document,
        thumbnailSize = thumbnailSize,
        verticalPadding = BeamUi.space12,
        isSelected = document.id in selectedIds,
        isSelectionMode = selectedIds.isNotEmpty(),
        onClick = {
            if (selectedIds.isNotEmpty()) {
                onDocumentLongClick(document)
            } else {
                onDocumentClick(document)
            }
        },
        onLongClick = { onDocumentLongClick(document) },
        onAction = onAction,
        onMenuExpandedChange = { expanded ->
            onDocumentMenuExpandedChange(document.id, expanded)
        },
        onRequestThumbnail = onRequestThumbnail
    )
}
