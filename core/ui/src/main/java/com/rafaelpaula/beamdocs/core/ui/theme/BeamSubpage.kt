package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The sizes of the Settings subpages (Options in B, P3): the pinned bar, the privacy screen's
 * hero card and the signature screen with its source sheet. Minimums are heights a part may grow past, never fixed heights. Nothing
 * here is a colour: roles come from `BeamColors.current`.
 */
object BeamSubpage {
    val barMinHeight = 56.dp
    val backTarget = 48.dp
    val backIcon = 22.dp

    val heroPaddingVertical = 22.dp
    val heroTile = 56.dp
    val heroTileIcon = 28.dp

    val signaturePreviewMinHeight = 150.dp
    val signatureStatusDisc = 40.dp

    /** How much further in than the card's padding the status row starts. */
    val signatureStatusInset = 4.dp
    val signatureContentGap = 14.dp
    val signatureButtonPaddingHorizontal = 22.dp

    /** The outline of the one destructive button, heavier than a hairline because it carries the button. */
    val dangerOutline = 1.5.dp

    val sourceTileMinHeight = 112.dp
    val sourceTileRadius = 24.dp
    val sourceTileDisc = 48.dp
}
