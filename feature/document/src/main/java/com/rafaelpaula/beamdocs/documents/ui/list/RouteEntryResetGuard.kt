package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter

/**
 * The documents surfaces share one query, filter and selection state. Entering a surface resets it
 * only when another surface owned it last: switching tabs or opening a nested list resets, while
 * coming back from a screen opened above the surface, such as Detail, or a rotation keeps it.
 */
internal class RouteEntryResetGuard {
    data class SurfaceKey(
        val topLevelMode: DocumentsTopLevelMode,
        val documentListFilter: DocumentListFilter?
    )

    private var owner: SurfaceKey? = null

    fun shouldResetOnEntry(surface: SurfaceKey): Boolean {
        val reset = surface != owner
        owner = surface
        return reset
    }

    /**
     * Whether [surface]'s entry is still going to reset the shared state, read without claiming it.
     * A composing route uses it to know the view it asks for before its entry effect has run.
     */
    fun isResetPending(surface: SurfaceKey): Boolean = surface != owner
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
