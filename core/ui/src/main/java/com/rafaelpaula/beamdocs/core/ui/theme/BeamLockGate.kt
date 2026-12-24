package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The sizes of the App Lock gate (Options in B, C1). Minimums are heights a part may grow past,
 * never fixed heights. Nothing here is a colour: the roles are `lockGate*` in `BeamColors.current`.
 */
object BeamLockGate {
    val columnMaxWidth = 412.dp
    val sealMaxSize = 248.dp

    /**
     * The gate is compact when it is narrower than this, or at large text (`isLargeFontScale` of
     * [BeamUi.adaptivePolicyFor]) at any width. Compact gives the texts room, so that the long Dutch,
     * German and French words stay whole.
     */
    val compactBelowWidth = 360.dp

    val buttonMinHeight = 56.dp

    /** The side padding of the gate, and the one inside its button. */
    val sidePadding = BeamUi.space32
    val sidePaddingCompact = BeamUi.space24
    val buttonPadding = BeamUi.space16
}
