package com.rafaelpaula.beamdocs.core.ui.components

import android.app.Activity
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalView
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.BottomShellSurfaceDark

/**
 * The docked bottom bar's surface, shared by the shell's tabs and Detail's actions so
 * the two cannot drift apart: the page background under a top hairline in the light
 * theme, its own graphite without a line in the dark theme.
 */
@Immutable
data class BeamBottomBarSurface(
    val color: Color,
    /** The top hairline; `null` where the surface carries the edge on its own. */
    val line: Color?
)

@Composable
@ReadOnlyComposable
fun beamBottomBarSurface(): BeamBottomBarSurface {
    val palette = BeamColors.current
    return if (palette.isDark) {
        BeamBottomBarSurface(color = BottomShellSurfaceDark, line = null)
    } else {
        BeamBottomBarSurface(color = MaterialTheme.colorScheme.background, line = palette.bottomNavBorder)
    }
}

/**
 * Paints [surface] behind a bar. [extendBottomPx] carries it past the bar's own
 * bounds, for a bar laid out above the navigation-bar inset whose surface still has
 * to reach the screen edge.
 */
fun DrawScope.drawBeamBottomBarSurface(
    surface: BeamBottomBarSurface,
    alpha: Float = 1f,
    extendBottomPx: Float = 0f
) {
    drawRect(
        color = surface.color,
        size = Size(size.width, size.height + extendBottomPx),
        alpha = alpha
    )
    val line = surface.line ?: return
    val stroke = BeamUi.borderHairline.toPx()
    drawLine(
        color = line,
        start = Offset(0f, stroke / 2),
        end = Offset(size.width, stroke / 2),
        strokeWidth = stroke,
        alpha = alpha
    )
}

/**
 * Three-button navigation otherwise lays a system contrast scrim over a dark bar that
 * paints the navigation-bar inset itself. Turned off while [enabled], restored after.
 */
@Composable
fun BeamNavigationBarContrastOff(enabled: Boolean) {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as Activity).window
        val wasEnforced = window.isNavigationBarContrastEnforced
        window.isNavigationBarContrastEnforced = false
        onDispose { window.isNavigationBarContrastEnforced = wasEnforced }
    }
}
