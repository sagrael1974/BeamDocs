package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The dialog frame and the destructive confirmation (board B-Usun). Minimums are heights a part may
 * grow past, never fixed heights.
 */
object BeamDialogTokens {
    val paddingTop = 26.dp
    val paddingHorizontal = BeamUi.space24
    val paddingBottom = BeamUi.space20
    val blockGap = BeamUi.space12

    /** From the header (the destructive tile) to the title, and from the body to the buttons. */
    val headerGap = BeamUi.space16
    val buttonsGap = BeamUi.space20

    val destructiveTile = 52.dp
    val destructiveTileRadius = 18.dp
    val destructiveTileIcon = 26.dp
    val destructiveButtonMinHeight = BeamUi.buttonHeight
    val destructiveButtonGap = BeamUi.space10
    val destructiveCancelBorder = 2.dp
    val destructiveCancelPadding = 22.dp
    val destructiveConfirmPadding = 26.dp

    /** Keeps a label that wraps off the pill's edge; one line at 200% text still fits the minimum. */
    val destructiveButtonPaddingVertical = BeamUi.space6

    /**
     * White in light, the raised step in dark. Not [BeamSurface.surfaceFloating], which the dropdown
     * menu reads too.
     */
    val container: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.let { palette ->
            if (palette.isDark) palette.surfaceRaised else palette.surface
        }

    /** The outline that carries Cancel. `outline` is too faint on the dark container (Rafael, 2026-12-25). */
    val destructiveCancelOutline: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.let { palette ->
            if (palette.isDark) palette.outlineStrong else palette.outline
        }
}
