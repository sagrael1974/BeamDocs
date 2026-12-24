package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The sizes of the App Lock gate (Options in B, C1). Minimums are heights a part may grow past,
 * never fixed heights. Nothing here is a colour: the roles are `lockGate*` in `BeamColors.current`.
 */
object BeamLockGate {
    val tile = 96.dp
    val tileIcon = 44.dp

    /**
     * The gate is compact when it is narrower than this, or at large text (`isLargeFontScale` of
     * [BeamUi.adaptivePolicyFor]) at any width. Compact gives the texts room, so that the long Dutch,
     * German and French words stay whole.
     */
    val compactBelowWidth = 360.dp

    /**
     * The body's widest line, not in the compact gate. There it takes the whole column: the cap would
     * add a line, and the long French body would no longer fit a low split screen.
     */
    val bodyMaxWidth = 300.dp

    val buttonMinHeight = 56.dp
    val buttonIconGap = 10.dp

    /** The side padding of the gate, and the one inside its button. */
    val sidePadding = BeamUi.space32
    val sidePaddingCompact = BeamUi.space24
    val buttonPadding = 36.dp
    val buttonPaddingCompact = BeamUi.space16
}
