package com.rafaelpaula.beamdocs.core.ui.layout

import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * A window wide enough for two panes but of compact height - a phone in landscape. Stacking
 * chrome above and below the content starves such a window of height, so its chrome moves to the
 * side: Detail puts its dock beside the page and the shell turns its tabs into a navigation rail.
 * Both ask this one rule, so they switch at the same window.
 */
fun isWideCompactHeightWindow(width: Dp, height: Dp): Boolean =
    width >= BeamUi.mediumWidthBreakpoint && height < BeamUi.compactHeightBreakpoint
