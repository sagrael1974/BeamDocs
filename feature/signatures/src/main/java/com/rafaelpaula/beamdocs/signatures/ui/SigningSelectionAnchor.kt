package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates

/**
 * Where the selected element is on the screen, for its toolbar. The element lives inside
 * the page's zoom and the toolbar outside it, so the frame reports its image's bounds in
 * the root as the page moves, and the toolbar reads them against its own area. The report
 * has to come from [androidx.compose.ui.layout.onLayoutRectChanged]: the page pans and zooms
 * in a graphics layer, which moves nothing in layout, and `onGloballyPositioned` stayed
 * where the element was before a pan (measured on A065, 2026-10-25).
 *
 * It outlives the session object, which is rebuilt on every state change: one per session.
 */
@Stable
internal class SigningSelectionAnchor {
    var bounds: SelectedElementBounds? by mutableStateOf(null)
        private set

    fun report(elementId: Long, inRoot: Rect) {
        val next = SelectedElementBounds(elementId, inRoot)
        if (bounds != next) bounds = next
    }

    /** The element is no longer selected or on screen; a newer report from another one stays. */
    fun clear(elementId: Long) {
        if (bounds?.elementId == elementId) bounds = null
    }
}

internal data class SelectedElementBounds(val elementId: Long, val inRoot: Rect)

/**
 * Where these coordinates are in the root, not cut to an ancestor: the toolbar decides itself
 * what of the element is in view. For the toolbar's own area, which no layer moves.
 */
internal fun LayoutCoordinates.boundsInRootUnclipped(): Rect =
    findRootCoordinates().localBoundingBoxOf(this, clipBounds = false)
