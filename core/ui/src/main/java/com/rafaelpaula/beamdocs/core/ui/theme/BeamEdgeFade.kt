package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The one curve every scroll-edge fade uses, so content dissolves the same way under the
 * bottom shell and under the pinned Start actions. [clearY] and [opaqueY] are vertical
 * pixel positions in the drawing node; either may lie above the other.
 */
object BeamEdgeFade {
    fun brush(color: Color, clearY: Float, opaqueY: Float): Brush =
        Brush.verticalGradient(
            // Keep content readable near the clear edge; settle into the background at the opaque one.
            colorStops = arrayOf(
                0f to color.copy(alpha = 0f),
                0.25f to color.copy(alpha = 0.08f),
                0.5f to color.copy(alpha = 0.32f),
                0.75f to color.copy(alpha = 0.72f),
                1f to color
            ),
            startY = clearY,
            endY = opaqueY
        )
}
