package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The tab pill's surface (Redesign B): the `bottom-nav-container` fill, lifted by the Scan
 * button's elevation, in the caller's [shape]. The one place that reads the pill colour; the
 * caller keeps the geometry (which radius, one or two rows of tabs).
 */
fun Modifier.beamTabPillSurface(shape: Shape): Modifier = composed {
    val container = BeamColors.current.bottomNavContainer
    shadow(elevation = BeamUi.fabElevation, shape = shape, clip = false)
        .background(container, shape)
}
