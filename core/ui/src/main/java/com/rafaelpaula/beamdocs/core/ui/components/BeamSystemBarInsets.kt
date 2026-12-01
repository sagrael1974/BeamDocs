@file:OptIn(ExperimentalLayoutApi::class)

package com.rafaelpaula.beamdocs.core.ui.components

import android.os.Build
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.unit.Dp

/*
 * The one owner of the system-bar insets the top-level shell lays out on: the tab header frame
 * ([BeamTopLevelHeaderFrame]) and the bottom shell (slot, Scan, snackbar host).
 *
 * Rule: on API 30 and newer these read the bars' insets ignoring their visibility; below API 30
 * exactly the visible insets, as before. Why: an activity on top that hides the system bars (the
 * ML Kit document scanner) makes the hidden BeamDocs window lay out for a frame with a 0 status
 * bar (and on return a 0 navigation bar). The header and the bottom shell then change size, the
 * Start list's viewport grows, and a list at its end is clamped to a new offset that stays after
 * the bars come back. BeamDocs never hides the bars itself, so while it is on top the two readings
 * are equal and nothing moves.
 */

/** [visible] below API 30, [ignoringVisibility] from API 30: the shell's stable bar insets. */
internal fun <T> stableSystemBarInsets(sdkInt: Int, visible: T, ignoringVisibility: T): T =
    if (sdkInt >= Build.VERSION_CODES.R) ignoringVisibility else visible

private val stableStatusBars: WindowInsets
    @Composable get() = stableSystemBarInsets(
        sdkInt = Build.VERSION.SDK_INT,
        visible = WindowInsets.statusBars,
        ignoringVisibility = WindowInsets.statusBarsIgnoringVisibility
    )

private val stableNavigationBars: WindowInsets
    @Composable get() = stableSystemBarInsets(
        sdkInt = Build.VERSION.SDK_INT,
        visible = WindowInsets.navigationBars,
        ignoringVisibility = WindowInsets.navigationBarsIgnoringVisibility
    )

/** `statusBarsPadding()` that does not follow the status bar's visibility (see the file rule). */
fun Modifier.stableStatusBarsPadding(): Modifier = composed { windowInsetsPadding(stableStatusBars) }

/** `navigationBarsPadding()` that does not follow the navigation bar's visibility (see the file rule). */
fun Modifier.stableNavigationBarsPadding(): Modifier = composed { windowInsetsPadding(stableNavigationBars) }

/** The navigation bar's bottom inset, not following its visibility (see the file rule). */
@Composable
fun stableNavigationBarsBottom(): Dp = stableNavigationBars.asPaddingValues().calculateBottomPadding()
