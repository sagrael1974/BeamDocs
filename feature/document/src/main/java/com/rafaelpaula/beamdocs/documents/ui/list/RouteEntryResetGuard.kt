package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter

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
}
