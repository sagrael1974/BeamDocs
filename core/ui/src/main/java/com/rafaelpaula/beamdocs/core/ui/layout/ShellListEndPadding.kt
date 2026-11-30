package com.rafaelpaula.beamdocs.core.ui.layout

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * How far a top-level list ends above the bottom of its destination, given by the shell that hosts
 * it (step 2 slice 2.3a). The destination already ends above the shell's slot; this clears what the
 * shell puts over the content - Scan floating above the bar - plus a gap. The bottom shell provides
 * its measured value; without one (the navigation rail, tests, previews) it is
 * [BeamUi.topLevelBottomShellListPadding].
 */
val LocalShellListEndPadding = compositionLocalOf<Dp> { BeamUi.topLevelBottomShellListPadding }
