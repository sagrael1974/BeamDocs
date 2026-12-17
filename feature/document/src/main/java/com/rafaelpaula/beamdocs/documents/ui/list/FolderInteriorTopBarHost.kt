package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTopBar
import com.rafaelpaula.beamdocs.documents.ui.list.home.selectedViewLabel

/** Whether this binding's list is scoped to one folder: [isScopedToOneFolder], the one owner. */
internal val DocumentsScreenBinding.isFolderInterior: Boolean
    get() = isScopedToOneFolder(filters.currentFilter, filters.documentListFilter)

/** The folder's name as both the hero and the interior bar show it. */
@Composable
internal fun DocumentsScreenBinding.folderInteriorName(): String =
    selectedViewLabel(filters.currentFilter, filters.quickFilter, folders)

/**
 * The bar of a list scoped to one folder (S3-B3c). It names the folder while the list reports the
 * hero off screen ([DocumentsScreenState.isFolderHeroOnScreen]). The overflow keeps today's rule:
 * shown while the list has documents; Back and Search act as the list's Material bar did. Search
 * is offered as [DocumentsScreenModes.folderListOffersSearch] says (rule M2), as Start's bar passes
 * a nullable click.
 */
@Composable
internal fun FolderInteriorTopBarHost(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    selectionCount: Int
) {
    FolderInteriorTopBar(
        folderName = binding.folderInteriorName(),
        heroOnScreen = state.isFolderHeroOnScreen(binding.pageKey),
        selectionCount = selectionCount,
        actions = binding.listActions(state = state, overflowVisible = modes.hasDocumentsForOverflow),
        onNavigateBack = binding.onNavigateBack,
        onSearchClick = { state.isSearchMode = true }.takeIf { modes.folderListOffersSearch },
        onClearSelection = { binding.callbacks.onAction(DocumentsAction.ClearSelection) },
        searchFocusReturn = state.searchFocusReturn
    )
}
