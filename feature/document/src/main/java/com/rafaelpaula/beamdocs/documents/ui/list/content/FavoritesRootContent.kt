package com.rafaelpaula.beamdocs.documents.ui.list.content

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsFilterBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListLayout
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.components.InlineDocumentSearchArea
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/** Favorites root: inline search area plus either the favorites empty state or the list. */
@Composable
internal fun FavoritesRootContent(
    documents: List<DocumentUiModel>,
    selectedIds: Set<Long>,
    search: InlineSearchBinding,
    filters: DocumentsFilterBinding,
    layout: DocumentsListLayout,
    callbacks: DocumentsListCallbacks,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    showEmptyState: Boolean
) {
    Column(modifier = Modifier.fillMaxSize()) {
        InlineDocumentSearchArea(
            search = search,
            horizontalPadding = layout.horizontalContentPadding
        )
        if (showEmptyState) {
            FavoritesEmptyState(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalPadding = layout.horizontalContentPadding + BeamUi.space12,
                bottomContentPadding = layout.bottomContentPadding
            )
        } else {
            DocumentsListSection(
                documents = documents,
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
    Column(
        modifier = modifier.padding(
            start = horizontalPadding,
            top = BeamUi.space48,
            end = horizontalPadding,
            bottom = bottomContentPadding
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(BeamRadius.pill),
            color = BeamColors.current.surfaceMuted,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            border = BorderStroke(BeamUi.borderHairline, BeamColors.current.borderSoft)
        ) {
            Icon(
                imageVector = BeamIcons.Favorite,
                contentDescription = null,
                modifier = Modifier
                    .padding(BeamUi.space16)
                    .size(BeamUi.iconLg)
            )
        }
        Spacer(Modifier.height(BeamUi.space16))
        Text(
            text = stringResource(R.string.favorites_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(BeamUi.space8))
        Text(
            text = stringResource(R.string.favorites_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
