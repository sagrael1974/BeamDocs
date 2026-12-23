package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The sizes of the App Lock gate (Options in B, C1). Minimums are heights a part may grow past,
 * never fixed heights. Nothing here is a colour: the roles are `lockGate*` in `BeamColors.current`.
 */
object BeamLockGate {
    val tile = 96.dp
    val tileIcon = 36.dp

    val buttonMinHeight = 56.dp
    val buttonIconGap = 10.dp

    /**
     * The side padding of the gate, and inside its button. At large text (`isLargeFontScale` of
     * [BeamUi.adaptivePolicyFor]) the narrower one keeps the long German and French words whole.
     */
    val sidePadding = BeamUi.space40
    val sidePaddingLargeText = BeamUi.space24
}
