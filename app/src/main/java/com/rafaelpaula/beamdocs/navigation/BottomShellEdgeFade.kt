package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamEdgeFade
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** The measured visible area of the bottom shell in destination-local pixels. */
internal data class BottomShellBounds(val topY: Float, val bottomY: Float)

/** The rows of a destination the edge fade covers: clear at [startY], opaque from [endY] to the bottom edge. */
internal data class BottomShellEdgeFadeBand(val startY: Float, val endY: Float)

/**
 * Measures the visible bottom-shell area before calculating its edge fade. Keeping this separate
 * lets drawing depend on measured geometry without inferring the shell edge a second time.
 */
internal fun bottomShellBounds(
    containerHeight: Float,
    bottomShellHeight: Float
): BottomShellBounds? {
    if (containerHeight <= 0f || bottomShellHeight <= 0f) return null
    return BottomShellBounds(
        topY = (containerHeight - bottomShellHeight).coerceAtLeast(0f),
        bottomY = containerHeight
    )
}

/**
 * Where the fade under the floating bottom shell lies, in the destination's own pixels. It starts
 * [fadeAbove] above [shellBounds]' top and reaches full coverage only at the window edge.
 * Content stays visible behind Scan and dissolves through the navigation area, not above it.
 */
internal fun bottomShellEdgeFadeBand(
    shellBounds: BottomShellBounds,
    fadeAbove: Float
): BottomShellEdgeFadeBand? =
    BottomShellEdgeFadeBand(
        startY = (shellBounds.topY - fadeAbove).coerceAtLeast(0f),
        endY = shellBounds.bottomY
    ).takeIf { it.endY > it.startY }

/**
 * Draws the edge fade over the destination's content in [color], the background that content
 * scrolls on. It only draws - no pointer input, focus or semantics - so a swipe that starts in the
 * band still reaches the list. The shell's bottom bar and snackbar host are drawn after the
 * destination and stay above it.
 */
internal fun Modifier.bottomShellEdgeFade(bottomShellHeight: Dp, color: Color): Modifier =
    drawWithCache {
        val shellBounds = bottomShellBounds(
            containerHeight = size.height,
            bottomShellHeight = bottomShellHeight.toPx()
        )
        val band = shellBounds?.let {
            bottomShellEdgeFadeBand(
                shellBounds = it,
                fadeAbove = BeamUi.topLevelBottomShellFadeAbove.toPx()
            )
        }
        // Keep content behind the controls; settle into the background at the window edge.
        val brush = band?.let { BeamEdgeFade.brush(color, clearY = it.startY, opaqueY = it.endY) }
        onDrawWithContent {
            drawContent()
            if (band != null && brush != null) {
                drawRect(
                    brush = brush,
                    topLeft = Offset(0f, band.startY),
                    size = Size(size.width, size.height - band.startY)
                )
            }
        }
    }
