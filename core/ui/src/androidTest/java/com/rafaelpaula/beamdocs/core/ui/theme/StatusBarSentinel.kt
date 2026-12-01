package com.rafaelpaula.beamdocs.core.ui.theme

import android.view.Window
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * An opaque status bar colour that no BeamDocs theme uses. A test paints it on the window before the
 * first composition; a theme that writes the status bar colour replaces it, so reading it back proves
 * that no theme wrote one (`docs/design.md` -> Theme switch (F4a)).
 */
internal val StatusBarSentinel = Color(0xFF13A579)

@Suppress("DEPRECATION")
internal fun Window.paintStatusBarSentinel() {
    statusBarColor = StatusBarSentinel.toArgb()
}

@Suppress("DEPRECATION")
internal val Window.statusBarArgb: Int
    get() = statusBarColor
