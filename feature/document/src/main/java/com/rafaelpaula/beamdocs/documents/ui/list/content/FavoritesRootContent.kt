package com.rafaelpaula.beamdocs.documents.ui.list.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListData
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsFilterBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListLayout
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustration
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustrationKind
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/** Favorites root: the favorites empty state or the list; search opens as the full-screen overlay. */
@Composable
internal fun FavoritesRootContent(
    data: DocumentListData,
    selectedIds: Set<Long>,
    filters: DocumentsFilterBinding,
    layout: DocumentsListLayout,
    callbacks: DocumentsListCallbacks,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    showEmptyState: Boolean
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (showEmptyState) {
            FavoritesEmptyState(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalPadding = layout.horizontalContentPadding + BeamUi.space12,
                bottomContentPadding = layout.bottomContentPadding
            )
        } else {
            DocumentsListSection(
                data = data,
                selectedIds = selectedIds,
                filters = filters,
                layout = layout,
                callbacks = callbacks,
                remindersByDocumentId = remindersByDocumentId,
                presentation = DocumentsListPresentation(
                    card = DocumentCardPresentation.FavoritesList
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FavoritesEmptyState(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = BeamUi.space32,
    bottomContentPadding: Dp = BeamUi.space24
) {
    BoxWithConstraints(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(
                    start = horizontalPadding,
                    top = BeamUi.space48,
                    end = horizontalPadding,
                    bottom = bottomContentPadding
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            EmptyStateIllustration(kind = EmptyStateIllustrationKind.Favorites)
            Spacer(Modifier.height(BeamUi.space16))
            Text(
                text = stringResource(R.string.favorites_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(BeamUi.space8))
            // The step names the menu entry by its own resource, so the hint cannot drift from the menu.
            Text(
                text = stringResource(
                    R.string.favorites_empty_body,
                    stringResource(R.string.action_add_to_favorites)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
