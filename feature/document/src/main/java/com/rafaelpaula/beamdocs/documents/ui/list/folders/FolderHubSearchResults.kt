package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.documents.ui.list.folders.content.folderHubSearchSections

/**
 * Folder search results as the search overlay shows them. The overlay owns the field and Back,
 * and the root hub underneath keeps reporting its own state, so this list only renders results
 * and keeps its own folder selection and swipe consistent with them.
 */
@Composable
internal fun FolderHubSearchResults(
    data: FolderHubData,
    search: FolderHubSearchInput,
    filters: FolderHubFilterInput,
    actions: FolderHubActions,
    horizontalPadding: Dp,
    bottomContentPadding: Dp
) {
    val state = rememberFolderHubContentState(data = data, search = search, filters = filters)
    val interaction = state.interaction
    val listState = rememberLazyListState()
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            interaction.openSwipeFolderId.value = null
        }
    }
    LaunchedEffect(state.selectableFolderIds) {
        interaction.selectedFolderIds.value =
            interaction.selectedFolderIds.value.intersect(state.selectableFolderIds)
        if (interaction.openSwipeFolderId.value !in state.selectableFolderIds) {
            interaction.openSwipeFolderId.value = null
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding),
        contentPadding = PaddingValues(bottom = bottomContentPadding)
    ) {
        folderHubSearchSections(state = state, search = search, actions = actions)
    }
}
