package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember

/**
 * Whether the Start root last presented a result with documents (UI System, Start loading; App
 * Flow, Start / Home Route, search overlay). A Start reload after such a result (in practice the
 * search closing with a query) keeps the search field in the loading header, so the list area
 * does not grow under a header that has not changed yet and the saved position is not clamped.
 *
 * [remembered] is the answer before [uiState]: a result of the preview or of the library, also
 * one with zero hits for a query, answers by the library's whole count; an empty result, a result
 * of any other view and the screen-wide error clear it; loading keeps it.
 */
internal fun startLibraryHasDocumentsAfter(remembered: Boolean, uiState: DocumentsUiState): Boolean =
    when (uiState) {
        DocumentsUiState.Loading -> remembered
        is DocumentsUiState.Success -> uiState.identity.isStartRootResult() && uiState.homeViewCounts.all > 0
        is DocumentsUiState.Empty,
        is DocumentsUiState.Error -> false
    }

private fun DocumentsResultIdentity?.isStartRootResult(): Boolean =
    this == DocumentsResultIdentity.HomePreview ||
        (this is DocumentsResultIdentity.Library && topLevelMode == DocumentsTopLevelMode.Home)

/**
 * [startLibraryHasDocumentsAfter] kept by the screen for [binding]'s page while it is the Start
 * root; any other page answers false. Held in composition only, never saved: after recreation the
 * presented result answers again.
 */
@Composable
internal fun rememberStartLibraryHasDocuments(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    uiState: DocumentsUiState
): Boolean {
    val committed = remember(binding.pageKey) { StartLibraryMemory() }
    val hasDocuments = modes.surface == DocumentsSurface.Start &&
        startLibraryHasDocumentsAfter(committed.hasDocuments, uiState)
    SideEffect { committed.hasDocuments = hasDocuments }
    return hasDocuments
}

/**
 * Whether the Start loading header is shown: on the loading Start, and, once Start is known to
 * have documents, also while a selection carried out of the search waits for the preview, so
 * the plain list's shorter header never stands in for Start's (count, Clear, field disabled).
 */
internal fun DocumentsScreenModes.showsStartLoadingHeader(startHasDocuments: Boolean): Boolean =
    contentState == DocumentsContentState.HomeLoading ||
        (
            startHasDocuments &&
                surface == DocumentsSurface.Start &&
                isSelectionMode &&
                contentState == DocumentsContentState.Loading
            )

/** The last committed answer; a plain holder, written only after a composition is applied. */
private class StartLibraryMemory {
    var hasDocuments: Boolean = false
}
