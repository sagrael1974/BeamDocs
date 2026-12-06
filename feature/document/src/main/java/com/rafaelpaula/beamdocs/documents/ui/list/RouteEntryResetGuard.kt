package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The documents surfaces share one query, filter and selection state. Entering a surface resets it
 * only when another surface owned it last: switching tabs or opening a nested list resets, while
 * coming back from a screen opened above the surface, such as Detail, or a rotation keeps it.
 *
 * The owner is observable ([resetPendingOf]) for the route that becomes the current back stack entry
 * again while still composed; reads in composition ([isResetPending]) stay unobserved, so no frame
 * recomposes because of the guard itself.
 */
internal class RouteEntryResetGuard {
    data class SurfaceKey(
        val topLevelMode: DocumentsTopLevelMode,
        val documentListFilter: DocumentListFilter?
    )

    private val owner = MutableStateFlow<SurfaceKey?>(null)

    fun shouldResetOnEntry(surface: SurfaceKey): Boolean {
        val reset = surface != owner.value
        owner.value = surface
        return reset
    }

    /**
     * Whether [surface]'s entry is still going to reset the shared state, read without claiming it.
     * A composing route uses it to know the view it asks for before its entry effect has run.
     */
    fun isResetPending(surface: SurfaceKey): Boolean = surface != owner.value

    /** [isResetPending] for [surface], now and after every change of owner. */
    fun resetPendingOf(surface: SurfaceKey): Flow<Boolean> =
        owner.map { current -> surface != current }.distinctUntilChanged()
}

internal val DocumentsRouteEntry.surfaceKey: RouteEntryResetGuard.SurfaceKey
    get() = RouteEntryResetGuard.SurfaceKey(topLevelMode, documentListFilter)

/** The view a surface asks for when it takes the shared state over: no query, no selection. */
internal data class DocumentsEntryView(
    val topLevelMode: DocumentsTopLevelMode,
    val currentFilter: FolderFilter,
    val categoryFilter: String?,
    val quickFilter: QuickFilter?
)

/** A nested document list always reads the library in [DocumentsTopLevelMode.Home]. */
internal val DocumentsRouteEntry.entryView: DocumentsEntryView
    get() = documentListFilter?.let(::documentListEntryView) ?: topLevelEntryView(topLevelMode)

internal fun topLevelEntryView(mode: DocumentsTopLevelMode): DocumentsEntryView =
    DocumentsEntryView(
        topLevelMode = mode,
        currentFilter = FolderFilter.All,
        categoryFilter = null,
        quickFilter = null
    )

internal fun documentListEntryView(filter: DocumentListFilter): DocumentsEntryView =
    DocumentsEntryView(
        topLevelMode = DocumentsTopLevelMode.Home,
        currentFilter = when (filter) {
            DocumentListFilter.ALL,
            DocumentListFilter.RECENT -> FolderFilter.All
            DocumentListFilter.UNASSIGNED -> FolderFilter.Unfiled
        },
        categoryFilter = null,
        quickFilter = when (filter) {
            DocumentListFilter.ALL,
            DocumentListFilter.UNASSIGNED -> null
            DocumentListFilter.RECENT -> QuickFilter.Recent
        }
    )
