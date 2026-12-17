package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem

/**
 * The search overlay's result layout (Szukaj in B, 2026-12-17), shared by Start and Dokumenty:
 * a count line instead of headings, then the documents flat, each card with its date. Nested
 * search keeps the list's own layout and never reaches this file.
 */
internal fun LazyListScope.searchResultDocuments(
    items: List<DocumentListItem>,
    keyPrefix: String,
    card: @Composable LazyItemScope.(item: DocumentListItem.Document, showSeparatorAbove: Boolean) -> Unit
) {
    val documents = items.filterIsInstance<DocumentListItem.Document>()
    if (documents.isEmpty()) return
    item(key = "${keyPrefix}count") {
        SearchResultCount(count = documents.size)
    }
    itemsIndexed(
        items = documents,
        key = { _, item -> keyPrefix + item.key }
    ) { index, item ->
        card(item, index > 0)
    }
}

/** "3 dokumenty" above the documents: a semantic heading, not drawn without documents. */
@Composable
internal fun SearchResultCount(count: Int, modifier: Modifier = Modifier) {
    Text(
        text = pluralStringResource(R.plurals.folder_document_count, count, count),
        style = MaterialTheme.typography.labelLarge,
        color = BeamColors.current.textSub,
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() }
            .padding(top = BeamUi.searchCountTop, bottom = BeamUi.searchCountBottom)
            .padding(horizontal = BeamUi.searchCountInset)
    )
}

/**
 * The no-results block of the overlay: a magnifier tile and "Brak wyników dla: …", which wraps.
 * It offers no "clear search" link: the X in the field does that. [action] is Dokumenty's
 * "Utwórz folder „…”"; Start has none.
 */
@Composable
internal fun SearchNoResults(
    query: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val palette = BeamColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = BeamUi.space8, end = BeamUi.space8, top = BeamUi.searchEmptyTop, bottom = BeamUi.space48),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        Box(
            modifier = Modifier
                .size(BeamUi.searchEmptyTile)
                .background(palette.surfaceRaised, RoundedCornerShape(BeamUi.searchEmptyTileRadius)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = BeamIcons.Search,
                contentDescription = null,
                tint = palette.textSub,
                modifier = Modifier.size(BeamUi.searchEmptyTileIcon)
            )
        }
        Text(
            text = stringResource(R.string.search_empty_for_query, query.trim()),
            style = MaterialTheme.typography.headlineLarge,
            color = palette.text,
            textAlign = TextAlign.Center,
            // 20 dp under the tile (the board's 14 dp gap and 6 dp margin); the button keeps the 16 dp gap.
            modifier = Modifier
                .padding(top = BeamUi.space4)
                .fillMaxWidth()
                .semantics { heading() }
        )
        action?.invoke()
    }
}
