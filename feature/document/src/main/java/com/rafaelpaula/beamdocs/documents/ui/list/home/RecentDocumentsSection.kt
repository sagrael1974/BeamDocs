package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction

@Composable
internal fun RecentDocumentsSection(
    documents: List<DocumentUiModel>,
    thumbnailSize: Dp = BeamUi.thumbnailCompact,
    cardSpacing: Dp = BeamUi.space8,
    showViewAll: Boolean = documents.size > 3,
    onViewAllClick: () -> Unit,
    selectedIds: Set<Long> = emptySet(),
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    Column {
        BeamSectionHeader(
            title = stringResource(R.string.recent_documents),
            actionText = if (showViewAll) stringResource(R.string.view_all) else null,
            onActionClick = if (showViewAll) onViewAllClick else null
        )
        Spacer(Modifier.height(BeamUi.space12))
        Column(verticalArrangement = Arrangement.spacedBy(cardSpacing)) {
            documents.forEach { document ->
                key(document.id) {
                    HomeDocumentCard(
                        document = document,
                        thumbnailSize = thumbnailSize,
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
                        onRequestThumbnail = onRequestThumbnail
                    )
                }
            }
        }
    }
}

