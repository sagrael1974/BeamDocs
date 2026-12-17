package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchOverlay
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchOverlayField
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchOverlaySelection
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchNoResults
import com.rafaelpaula.beamdocs.documents.ui.list.components.searchResultDocuments
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardSelection
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardStatus
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.list.content.FoldersSearchResultsContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.foldersRootData

/** A top-level tab whose search opens as the full-screen [SearchOverlay]. */
internal enum class DocumentsSearchSurface { Home, Folders }

/**
 * The tab whose overlay search is available, or null. A nested list or a drill-down keeps the
 * search top bar it already has.
 */
internal fun documentsSearchSurfaceOf(
    topLevelMode: DocumentsTopLevelMode,
    forceDocumentList: Boolean,
    hasActiveViewFilter: Boolean
): DocumentsSearchSurface? =
    if (forceDocumentList || hasActiveViewFilter) {
        null
    } else {
        when (topLevelMode) {
            DocumentsTopLevelMode.Home -> DocumentsSearchSurface.Home
            DocumentsTopLevelMode.Folders -> DocumentsSearchSurface.Folders
        }
    }

/** An open field or a query that is still applied keeps the overlay up, as it kept the inline field. */
internal fun isSearchOverlayVisible(search: InlineSearchBinding?): Boolean =
    search != null && (search.state.expanded || search.query.isNotBlank())

/**
 * Hosts the search overlay above the whole documents screen, header included, and reports its
 * visibility so the shell can step its navigation aside while the keyboard is up.
 */
@Composable
internal fun DocumentsSearchOverlayHost(
    binding: DocumentsScreenBinding,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout,
    onVisibleChanged: (Boolean) -> Unit
) {
    val surface = documentsSearchSurfaceOf(
        topLevelMode = binding.topLevelMode,
        forceDocumentList = binding.forceDocumentList,
        hasActiveViewFilter = binding.filters.hasActiveViewFilter
    )
    val search = when (surface) {
        DocumentsSearchSurface.Home -> binding.homeSearchBinding(state)
        DocumentsSearchSurface.Folders -> binding.folderSearchBinding(state)
        null -> null
    }
    val visible = isSearchOverlayVisible(search)
    val latestOnVisibleChanged by rememberUpdatedState(onVisibleChanged)
    LaunchedEffect(visible) { latestOnVisibleChanged(visible) }
    DisposableEffect(Unit) { onDispose { latestOnVisibleChanged(false) } }
    if (search == null) return

    // The overlay renders the design of its registry entry (Search: Redesign B since 2026-12-17).
    // The visibility report above stays outside, whatever renders.
    BeamScreenTheme(BeamScreen.Search) {
        SearchOverlay(
            visible = visible,
            field = SearchOverlayField(
                query = search.query,
                placeholder = stringResource(
                    if (surface == DocumentsSearchSurface.Folders) {
                        R.string.folder_search_placeholder
                    } else {
                        R.string.search_documents_pro
                    }
                ),
                openRequestVersion = search.state.openRequestVersion,
                onQueryChange = search.onQueryChange,
                onFocusChanged = search.onFocusChanged,
                onClose = search.onClose
            ),
            selection = selectedIds.takeIf { it.isNotEmpty() }?.let { ids ->
                SearchOverlaySelection(
                    count = ids.size,
                    onClear = { binding.callbacks.onAction(DocumentsAction.ClearSelection) }
                )
            },
            horizontalPadding = layout.horizontalContentPadding
        ) {
            if (search.query.isBlank()) return@SearchOverlay
            if (surface == DocumentsSearchSurface.Folders) {
                FoldersSearchResultsContent(
                    data = binding.foldersRootData(uiState),
                    search = binding.folderSearch,
                    onSearchClose = search.onClose,
                    screenState = state,
                    callbacks = binding.callbacks,
                    layout = layout
                )
            } else {
                StartSearchResults(
                    binding = binding,
                    uiState = uiState,
                    query = search.query,
                    selectedIds = selectedIds,
                    layout = layout
                )
            }
        }
    }
}

/**
 * Whether Start's overlay shows its no-results block: only for a completed result of the query in
 * the field. After a newer keystroke the old block is gone until the 300 ms debounce delivers the
 * new result; loading and error never show it.
 */
internal fun startSearchShowsNoResults(uiState: DocumentsUiState, query: String): Boolean {
    val success = uiState as? DocumentsUiState.Success ?: return false
    val computedFor = (success.identity as? DocumentsResultIdentity.Library)?.searchQuery ?: return false
    return success.documents.isEmpty() && computedFor.trim() == query.trim()
}

/** Results of the query the view model already applies, flat with their dates; a blank query shows nothing. */
@Composable
private fun StartSearchResults(
    binding: DocumentsScreenBinding,
    uiState: DocumentsUiState,
    query: String,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout
) {
    // Loading and error keep the overlay quiet rather than flashing a "no results" state.
    val success = uiState as? DocumentsUiState.Success ?: return
    if (success.documents.isEmpty()) {
        if (startSearchShowsNoResults(uiState, query)) {
            SearchNoResults(
                query = query,
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.horizontalContentPadding)
            )
        }
        return
    }
    val remindersByDocumentId = remember(success.allReminders) {
        success.allReminders.associateBy { it.documentId }
    }
    val onAction = binding.callbacks.onAction
    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier
            .fillMaxSize()
            .testTag(DocumentListTestTags.List),
        contentPadding = PaddingValues(
            start = layout.horizontalContentPadding,
            end = layout.horizontalContentPadding,
            bottom = layout.bottomContentPadding
        )
    ) {
        searchResultDocuments(items = success.searchResultItems, keyPrefix = "start-search-") { item, separated ->
            val doc = item.document
            HomeDocumentCard(
                document = doc,
                callbacks = DocumentCardCallbacks(
                    onClick = {
                        if (selectedIds.isNotEmpty()) {
                            onAction(DocumentsAction.ToggleSelection(doc.id))
                        } else {
                            onAction(DocumentsAction.DocumentClick(doc))
                        }
                    },
                    onLongClick = { onAction(DocumentsAction.ToggleSelection(doc.id)) },
                    onAction = onAction,
                    onMenuExpandedChange = binding.callbacks.onDocumentMenuExpandedChange,
                    onPressStart = { binding.callbacks.onDocumentPressStart(doc) },
                    thumbnails = binding.callbacks.thumbnails
                ),
                status = DocumentCardStatus(reminder = remindersByDocumentId[doc.id], date = item.cardDate),
                selection = DocumentCardSelection(
                    isSelected = doc.id in selectedIds,
                    isSelectionMode = selectedIds.isNotEmpty()
                ),
                showSeparatorAbove = separated,
                modifier = Modifier
                    .testTag(DocumentListTestTags.card(doc.id))
                    .animateItem()
            )
        }
        if (success.documents.any { it.ocrStatus == OcrStatus.PENDING || it.ocrStatus == OcrStatus.PROCESSING }) {
            item(key = "start-search-ocr-hint") {
                Text(
                    text = stringResource(R.string.ocr_search_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = BeamUi.space12)
                        .padding(horizontal = BeamUi.space4, vertical = BeamUi.space8)
                )
            }
        }
    }
}
