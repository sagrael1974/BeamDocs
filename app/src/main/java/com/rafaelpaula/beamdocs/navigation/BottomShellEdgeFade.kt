package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** The rows of a destination the edge fade covers: clear at [startY], opaque from [endY] to the bottom edge. */
internal data class BottomShellEdgeFadeBand(val startY: Float, val endY: Float)

/**
 * Where the fade under the floating bottom shell lies, in the destination's own pixels. It starts
 * [fadeAbove] above the top of the shell and is opaque [fadeInto] below it, so content dissolves
 * before it meets Scan and the tabs. Without a measured shell there is nothing to fade into.
 */
internal fun bottomShellEdgeFadeBand(
    containerHeight: Float,
    bottomShellHeight: Float,
    fadeAbove: Float,
    fadeInto: Float
): BottomShellEdgeFadeBand? {
    if (containerHeight <= 0f || bottomShellHeight <= 0f) return null
    val shellTop = containerHeight - bottomShellHeight
    val startY = (shellTop - fadeAbove).coerceAtLeast(0f)
    val endY = (shellTop + fadeInto).coerceAtMost(containerHeight)
    return if (endY > startY) BottomShellEdgeFadeBand(startY = startY, endY = endY) else null
}

/**
 * Draws the edge fade over the destination's content in [color], the background that content
 * scrolls on. It only draws - no pointer input, focus or semantics - so a swipe that starts in the
 * band still reaches the list. The shell's bottom bar and snackbar host are drawn after the
 * destination and stay above it.
 */
internal fun Modifier.bottomShellEdgeFade(bottomShellHeight: Dp, color: Color): Modifier =
    drawWithCache {
        val band = bottomShellEdgeFadeBand(
            containerHeight = size.height,
            bottomShellHeight = bottomShellHeight.toPx(),
            fadeAbove = BeamUi.topLevelBottomShellFadeAbove.toPx(),
            fadeInto = BeamUi.topLevelBottomShellFadeInto.toPx()
        )
        val brush = band?.let {
            Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0f), color),
                startY = it.startY,
                endY = it.endY
            )
        }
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
