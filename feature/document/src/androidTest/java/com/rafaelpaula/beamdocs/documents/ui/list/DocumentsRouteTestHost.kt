package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The view model's side of a route, driven by the test: the live search query the field writes,
 * the selection, the retries asked for and the result the streams emit. Emissions are set by the
 * test, never by a clock, so a test decides how many frames a late result of an earlier query
 * stays presented and how long a reload stays loading. Each emission carries the library's whole
 * count in `homeViewCounts`, as the stream does.
 */
internal class DocumentsRouteTestResults(initial: DocumentsUiState) {
    var query by mutableStateOf("")
        private set
    var selectedIds by mutableStateOf(emptySet<Long>())
        private set
    var retries by mutableStateOf(0)
        private set
    var result by mutableStateOf(initial)

    /** What the view model does with the actions the tests drive; the rest are not answered. */
    fun onAction(action: DocumentsAction) {
        when (action) {
            is DocumentsAction.SearchQueryChanged -> query = action.query
            is DocumentsAction.ToggleSelection ->
                selectedIds = if (action.id in selectedIds) selectedIds - action.id else selectedIds + action.id
            DocumentsAction.ClearSelection -> selectedIds = emptySet()
            DocumentsAction.RetryClick -> retries++
            else -> Unit
        }
    }
}

/**
 * The screen presented as the route presents it: the requested view comes from [entry] and the
 * live query in [results], and the page goes through [rememberDocumentsPresentedPage], so a result
 * that does not answer the request is held or shown as loading exactly as on the device.
 * [binding]'s own query is replaced by the live one.
 */
@Composable
internal fun DocumentsRouteTestHost(
    entry: DocumentsRouteEntry,
    binding: DocumentsScreenBinding,
    results: DocumentsRouteTestResults
) {
    val filters = binding.filters.copy(searchQuery = results.query)
    val page = rememberDocumentsPresentedPage(
        entry = entry,
        viewState = DocumentsRouteViewState(
            uiState = results.result,
            sortOrder = binding.sortOrder,
            folders = binding.folders,
            selectedIds = results.selectedIds,
            filters = filters
        ),
        entryResetPending = false
    )
    DocumentsScreen(
        binding = binding.copy(filters = filters),
        page = page,
        selectedIds = results.selectedIds,
        overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
    )
}
