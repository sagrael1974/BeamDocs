package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeaderFrame
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenState
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsSegment
import com.rafaelpaula.beamdocs.documents.ui.list.folders.isFolderViewAdjusted

/**
 * The Dokumenty root header: the tab's title and Search on both segments, plus the segment's own
 * action - the folder sort/show sheet with its active indicator on "Foldery", the shared document
 * sort on "Wszystkie".
 */
@Composable
internal fun DocumentsTabRootTopBar(state: DocumentsScreenState) {
    val segment = state.documentsSegment
    BeamTopLevelHeaderFrame {
        DocumentsTabRootTopBarContent(
            onSearchClick = state::openFolderSearch,
            segmentAction = when (segment) {
                DocumentsSegment.Folders -> if (state.folderFilterActionAvailable) {
                    val adjusted = isFolderViewAdjusted(state.folderSort, state.folderShowFilters)
                    TopActionPillAction(
                        icon = BeamIcons.Tune,
                        contentDescription = stringResource(R.string.folder_filter_sort),
                        showActiveDot = adjusted,
                        stateDescription = stringResource(R.string.folder_filter_state_active).takeIf { adjusted },
                        onClick = { state.showFolderFilterSheet = true }
                    )
                } else {
                    null
                }
                DocumentsSegment.All -> TopActionPillAction(
                    icon = BeamIcons.Sort,
                    contentDescription = stringResource(R.string.sort_title),
                    onClick = { state.showSortDialog = true }
                )
            }
        )
    }
}

@Composable
private fun DocumentsTabRootTopBarContent(
    onSearchClick: () -> Unit,
    segmentAction: TopActionPillAction?
) {
    val searchLabel = stringResource(R.string.folder_search_placeholder)
    BeamTopLevelHeader(
        title = stringResource(R.string.documents_header),
        modifier = Modifier
            .padding(
                start = BeamUi.space16,
                end = BeamUi.space16
            ),
        action = {
            TopActionPill(
                actions = buildList {
                    add(
                        TopActionPillAction(
                            icon = BeamIcons.Search,
                            contentDescription = searchLabel,
                            onClick = onSearchClick
                        )
                    )
                    segmentAction?.let(::add)
                }
            )
        }
    )
}

@Composable
internal fun FavoritesRootTopBar(
    scrolled: Boolean,
    onSearchClick: () -> Unit
) {
    BeamTopLevelHeaderFrame {
        BeamTopLevelHeader(
            title = stringResource(R.string.favorites),
            scrolled = scrolled,
            modifier = Modifier.padding(
                start = BeamUi.space16,
                end = BeamUi.space16
            ),
            action = {
                TopActionPill(
                    actions = listOf(
                        TopActionPillAction(
                            icon = BeamIcons.Search,
                            contentDescription = stringResource(R.string.search_documents_pro),
                            onClick = onSearchClick
                        )
                    )
                )
            }
        )
    }
}

@Composable
internal fun SearchTopAppBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier.statusBarsPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        // The field's own arrow is the only close affordance; a second back arrow beside it
        // would offer the same action twice.
        TopLevelInlineSearchRow(
            query = query,
            placeholder = placeholder,
            openRequestVersion = SearchTopAppBarOpensFocused,
            onQueryChange = onQueryChange,
            onFocusChanged = {},
            onClose = onClose,
            modifier = Modifier.padding(horizontal = BeamUi.space16, vertical = BeamUi.space8)
        )
    }
}

/** Search mode opens with the keyboard up, so the field asks for focus on first composition. */
private const val SearchTopAppBarOpensFocused = 1
