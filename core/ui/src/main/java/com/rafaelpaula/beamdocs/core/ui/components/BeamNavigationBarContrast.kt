package com.rafaelpaula.beamdocs.core.ui.components

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * Three-button navigation otherwise lays a system contrast scrim over a dark bar that
 * paints the navigation-bar inset itself. Turned off while [enabled], restored after.
 */
@Composable
fun BeamNavigationBarContrastOff(enabled: Boolean) {
    if (!enabled) return
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as Activity).window
        val wasEnforced = window.isNavigationBarContrastEnforced
        window.isNavigationBarContrastEnforced = false
        onDispose { window.isNavigationBarContrastEnforced = wasEnforced }
    }
}
