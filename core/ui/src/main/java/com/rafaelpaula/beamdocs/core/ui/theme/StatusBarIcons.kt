package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** The pages on screen that are dark in both modes. [ScannerAppTheme] reads it and writes the window. */
internal class StatusBarIconRequests {
    private var darkPages by mutableIntStateOf(0)

    val wantLightIcons: Boolean get() = darkPages > 0

    fun add() {
        darkPages++
    }

    fun remove() {
        darkPages--
    }
}

/** Null outside [ScannerAppTheme], where nobody owns the icons. */
internal val LocalStatusBarIconRequests = staticCompositionLocalOf<StatusBarIconRequests?> { null }

/**
 * Keeps the status bar icons light while the caller is composed, for a page under the bar that is
 * dark in light mode too. When it leaves, the icons follow the mode again. This only asks:
 * [ScannerAppTheme] stays the one writer, so a mode change cannot undo it.
 */
@Composable
fun LightStatusBarIcons() {
    val requests = LocalStatusBarIconRequests.current ?: return
    DisposableEffect(requests) {
        requests.add()
        onDispose(requests::remove)
    }
}
