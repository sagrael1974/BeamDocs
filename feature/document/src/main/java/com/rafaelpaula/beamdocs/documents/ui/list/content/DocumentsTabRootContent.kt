package com.rafaelpaula.beamdocs.documents.ui.list.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListData
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAllSegment
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsChipCounts
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsContentState
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListLayout
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenModes
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenState
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsSegment
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsSurface
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsUiState
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsChipRow
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsSegmentSwitch
import com.rafaelpaula.beamdocs.documents.ui.list.components.LoadingContent
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchClose
import com.rafaelpaula.beamdocs.documents.ui.list.documentsAllSegmentOf
import com.rafaelpaula.beamdocs.documents.ui.list.folderSearchBinding

/**
 * The Dokumenty tab root: the segment switch over "Wszystkie" (chips and the document list) or
 * "Foldery" (the folder hub). [uiState] is the root's read: loading, empty or loaded; an error
 * never reaches here. A drill-down still loading keeps the hub frame it always had.
 */
@Composable
internal fun DocumentsTabRootContent(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout
) {
    if (modes.surface != DocumentsSurface.FoldersHub) {
        FoldersRootContent(
            bottomContentPadding = layout.bottomContentPadding,
            data = binding.foldersRootData(uiState),
            search = binding.folderSearch,
            onSearchClose = { binding.folderSearchBinding(state).onClose(SearchClose.Navigation) },
            screenState = state,
            callbacks = binding.callbacks
        )
        return
    }
    val createdFromSearch = binding.folderSearch.createdFromSearch?.version
    // A folder created from Search counts as already handled if it was there when the root came
    // back or while "Wszystkie" showed; one created after the switch to "Foldery" reaches the hub.
    var staleCreatedFromSearch by remember { mutableStateOf(createdFromSearch) }
    SideEffect {
        if (state.documentsSegment != DocumentsSegment.Folders) staleCreatedFromSearch = createdFromSearch
    }
    val success = uiState as? DocumentsUiState.Success
    val loaded = uiState !is DocumentsUiState.Loading
    Column(modifier = Modifier.fillMaxSize()) {
        DocumentsSegmentSwitch(
            selected = state.documentsSegment,
            documentCount = success?.documents?.size ?: 0.takeIf { loaded },
            folderCount = binding.folders.size.takeIf { loaded },
            enabled = !modes.isSelectionMode,
            onSelect = state::selectDocumentsSegment,
            modifier = Modifier.padding(
                start = layout.horizontalContentPadding,
                end = layout.horizontalContentPadding,
                top = BeamUi.space8
            )
        )
        when (state.documentsSegment) {
            DocumentsSegment.Folders -> Box(modifier = Modifier.weight(1f)) {
                FoldersSegmentContent(
                    binding = binding,
                    state = state,
                    uiState = uiState,
                    layout = layout,
                    staleCreatedFromSearch = staleCreatedFromSearch
                )
            }
            DocumentsSegment.All -> AllDocumentsSegmentContent(
                binding = binding,
                modes = modes,
                state = state,
                uiState = uiState,
                selectedIds = selectedIds,
                layout = layout
            )
        }
    }
}

/**
 * Hands each tab reselect to the Dokumenty root once ([DocumentsScreenState.onTabReselect]): the
 * visible root segment scrolls to the top; in a drill-down it only counts as handled. Whatever the
 * root had not acted on is dropped when the root leaves (drill-down or error), never replayed on
 * its return; the root's empty and loaded content are one root here, so a load does not drop it.
 */
@Composable
internal fun DocumentsTabReselectEffect(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState
) {
    if (binding.topLevelMode != DocumentsTopLevelMode.Folders) return
    val rootShown = modes.surface == DocumentsSurface.FoldersHub &&
        modes.contentState != DocumentsContentState.Error
    if (rootShown) {
        DisposableEffect(state) { onDispose { state.onRootLeft() } }
    }
    val visibleRootSegment = when {
        modes.showFoldersRoot -> DocumentsSegment.Folders
        modes.showAllDocumentsRoot -> DocumentsSegment.All
        else -> null
    }
    val latestVisibleRootSegment by rememberUpdatedState(visibleRootSegment)
    val version = binding.folderSearch.tabReselectionVersion
    LaunchedEffect(version) { state.onTabReselect(version, latestVisibleRootSegment) }
}

/**
 * The hub, given a reselect only while it is fresh for this segment and a folder created from
 * Search only if it is newer than [staleCreatedFromSearch]: neither replays on a return.
 */
@Composable
private fun FoldersSegmentContent(
    binding: DocumentsScreenBinding,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    layout: DocumentsListLayout,
    staleCreatedFromSearch: Int?
) {
    FoldersRootContent(
        bottomContentPadding = layout.bottomContentPadding,
        data = binding.foldersRootData(uiState),
        search = binding.folderSearch.copy(
            createdFromSearch = binding.folderSearch.createdFromSearch
                ?.takeIf { it.version != staleCreatedFromSearch },
            tabReselectionVersion = state.rootReselect
                ?.takeIf { it.segment == DocumentsSegment.Folders }
                ?.version ?: 0
        ),
        onSearchClose = { binding.folderSearchBinding(state).onClose(SearchClose.Navigation) },
        screenState = state,
        callbacks = binding.callbacks
    )
}

@Composable
private fun ColumnScope.AllDocumentsSegmentContent(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout
) {
    val success = uiState as? DocumentsUiState.Success
    val chip = state.documentsChip
    val segment: DocumentsAllSegment? = remember(success, chip) {
        success?.let {
            documentsAllSegmentOf(
                library = DocumentListData(it.documents, it.listItems),
                dueDateDocumentIds = it.allReminders.mapTo(HashSet()) { reminder -> reminder.documentId },
                chip = chip
            )
        }
    }
    val remindersByDocumentId = remember(success?.allReminders) {
        success?.allReminders.orEmpty().associateBy { it.documentId }
    }
    val rootReselect = state.rootReselect
    LaunchedEffect(rootReselect) {
        if (rootReselect?.segment == DocumentsSegment.All) layout.listState.animateScrollToItem(0)
    }
    DocumentsChipRow(
        selected = chip,
        counts = segment?.chipCounts ?: zeroCountsUnless(uiState is DocumentsUiState.Loading),
        enabled = !modes.isSelectionMode && uiState !is DocumentsUiState.Loading,
        onToggle = state::toggleDocumentsChip,
        modifier = Modifier.padding(
            start = layout.horizontalContentPadding,
            end = layout.horizontalContentPadding,
            top = BeamUi.space8
        )
    )
    val content = Modifier.weight(1f)
    when {
        uiState is DocumentsUiState.Loading -> LoadingContent(
            leaving = false,
            modifier = content.padding(bottom = layout.bottomContentPadding)
        )
        // An empty library reads as the all-documents list does: "no documents yet".
        segment == null || segment.libraryCount == 0 -> DocumentsListSection(
            data = DocumentListData.Empty,
            selectedIds = selectedIds,
            filters = binding.filters.copy(documentListFilter = DocumentListFilter.ALL),
            layout = layout,
            callbacks = binding.callbacks,
            modifier = content
        )
        segment.visible.documents.isEmpty() -> DocumentsFilterEmptyState(
            onShowAll = state::clearDocumentsChip,
            layout = layout,
            modifier = content
        )
        else -> {
            val count = segment.visible.documents.size
            Text(
                text = pluralStringResource(R.plurals.folder_document_count, count, count),
                style = BeamRootControls.countLine,
                color = BeamColors.current.textSub,
                modifier = Modifier
                    .padding(
                        start = layout.horizontalContentPadding + BeamRootControls.pageTextInset,
                        end = layout.horizontalContentPadding,
                        top = BeamRootControls.countLineTop,
                        bottom = BeamRootControls.countLineBottom
                    )
                    .testTag(DocumentListTestTags.CountLine)
            )
            DocumentsListSection(
                data = segment.visible,
                selectedIds = selectedIds,
                filters = binding.filters,
                layout = layout,
                callbacks = binding.callbacks,
                remindersByDocumentId = remindersByDocumentId,
                modifier = content
            )
        }
    }
}

/** An empty library has zero in every chip; a library still read has no number yet. */
private fun zeroCountsUnless(loading: Boolean): DocumentsChipCounts? =
    if (loading) null else DocumentsChipCounts(important = 0, withDueDate = 0, unfiled = 0)

/** A chip that keeps no document: say so and offer the whole library back. */
@Composable
private fun DocumentsFilterEmptyState(
    onShowAll: () -> Unit,
    layout: DocumentsListLayout,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = layout.horizontalContentPadding + BeamUi.space12,
                end = layout.horizontalContentPadding + BeamUi.space12,
                bottom = layout.bottomContentPadding
            )
            .testTag(DocumentListTestTags.FilterEmpty),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.documents_filter_empty_title),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(BeamUi.space16))
        TextButton(
            onClick = onShowAll,
            colors = ButtonDefaults.textButtonColors(contentColor = BeamColors.current.primaryLabel)
        ) {
            Text(stringResource(R.string.documents_filter_show_all))
        }
    }
}
