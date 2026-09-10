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
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun FoldersRootTopBar(
    onSearchClick: () -> Unit,
    showFilterAction: Boolean,
    filterAdjusted: Boolean,
    onFilterClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = BeamUi.space8),
        color = MaterialTheme.colorScheme.background
    ) {
        FoldersSummaryTopBarContent(
            onSearchClick = onSearchClick,
            showFilterAction = showFilterAction,
            filterAdjusted = filterAdjusted,
            onFilterClick = onFilterClick
        )
    }
}

@Composable
private fun FoldersSummaryTopBarContent(
    onSearchClick: () -> Unit,
    showFilterAction: Boolean,
    filterAdjusted: Boolean,
    onFilterClick: () -> Unit
) {
    val searchLabel = stringResource(R.string.folder_search_placeholder)
    val filterLabel = stringResource(R.string.folder_filter_sort)
    val filterActiveState = stringResource(R.string.folder_filter_state_active)
    BeamTopLevelHeader(
        title = stringResource(R.string.folders),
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
                    if (showFilterAction) {
                        add(
                            TopActionPillAction(
                                icon = BeamIcons.Tune,
                                contentDescription = filterLabel,
                                showActiveDot = filterAdjusted,
                                stateDescription = filterActiveState.takeIf { filterAdjusted },
                                onClick = onFilterClick
                            )
                        )
                    }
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
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = BeamUi.space8),
        color = MaterialTheme.colorScheme.background
    ) {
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
