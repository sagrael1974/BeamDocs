package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The sizes of the Settings subpages (Options in B, P3): the pinned bar and the privacy
 * screen's hero card. Minimums are heights a part may grow past, never fixed heights. Nothing
 * here is a colour: roles come from `BeamColors.current`.
 */
object BeamSubpage {
    val barMinHeight = 56.dp
    val backTarget = 48.dp

    val heroPaddingVertical = 22.dp
    val heroTile = 56.dp
    val heroTileIcon = 28.dp
}
