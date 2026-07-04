package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction

@OptIn(ExperimentalFoundationApi::class)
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
            onActionClick = if (showViewAll) onViewAllClick else null,
            titleStyle = MaterialTheme.typography.titleMedium,
            titleFontWeight = FontWeight.SemiBold,
            showActionChevron = true
        )
        Spacer(Modifier.height(BeamUi.space12))
        BoxWithConstraints {
            val listState = rememberLazyListState()
            val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
            val cardWidth = (maxWidth - HOME_RECENT_CARD_PEEK).coerceAtLeast(280.dp)
            LazyRow(
                state = listState,
                flingBehavior = snapFlingBehavior,
                horizontalArrangement = Arrangement.spacedBy(cardSpacing)
            ) {
                items(
                    items = documents,
                    key = { document -> document.id }
                ) { document ->
                    RecentDocumentCard(
                        document = document,
                        thumbnailSize = thumbnailSize,
                        selectedIds = selectedIds,
                        modifier = Modifier.width(cardWidth),
                        onDocumentClick = onDocumentClick,
                        onDocumentLongClick = onDocumentLongClick,
                        onAction = onAction,
                        onRequestThumbnail = onRequestThumbnail
                    )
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
    modifier: Modifier = Modifier,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    HomeDocumentCard(
        document = document,
        thumbnailSize = thumbnailSize,
        verticalPadding = BeamUi.space16,
        emphasizedSurface = true,
        highlightedFolderPill = true,
        isSelected = document.id in selectedIds,
        isSelectionMode = selectedIds.isNotEmpty(),
        openQuickActionMenuOnLongClick = true,
        modifier = modifier,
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

private val HOME_RECENT_CARD_PEEK = 48.dp
