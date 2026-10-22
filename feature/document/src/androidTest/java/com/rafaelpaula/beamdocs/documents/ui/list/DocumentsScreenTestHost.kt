package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable

/**
 * The screen showing [uiState] as the page of [binding]'s own filters, as the route does once the
 * result answers the request. Tests of a single surface use it; the hold itself is a JVM test.
 */
@Composable
internal fun DocumentsScreen(
    binding: DocumentsScreenBinding,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    overlays: DocumentsOverlayState
) {
    DocumentsScreen(
        binding = binding,
        page = DocumentsPresentedPage(uiState = uiState, filters = binding.filters),
        selectedIds = selectedIds,
        overlays = overlays
    )
}
