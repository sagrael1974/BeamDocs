package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The dialog frame, the destructive confirmation (board B-Usun) and the neutral dialog with its text
 * field (boards B-Backup-Haslo). Minimums are heights a part may grow past, never fixed heights.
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

    /** The neutral dialog's circle above the title. */
    val tile = 48.dp
    val tileIcon = 22.dp

    /**
     * The room the frame must have, at 100% text, for the tile to be drawn. The frame's header does not
     * scroll, so in a shorter window (open keyboard, large text) the tile would take its height from the
     * field. The create-password dialog, the tallest with a tile, needs 614 dp in its longest state.
     */
    val tileMinHeight = 620.dp

    val confirmMinHeight = BeamUi.buttonHeight
    val confirmPadding = BeamUi.space24
    val cancelPadding = BeamUi.space16
    val confirmSpinner = BeamUi.iconMd
    val confirmSpinnerStroke = 2.5.dp
    const val confirmSpinnerTrackAlpha = 0.35f

    val fieldMinHeight = BeamUi.inputHeight
    val fieldRadius = BeamRadius.lg
    val fieldPaddingHorizontal = BeamUi.space16

    /** Keeps large text off the outline; one line at 100% still fits the minimum. */
    val fieldPaddingVertical = BeamUi.space8

    /** After a trailing icon, whose own 48 dp target already holds space around the glyph. */
    val fieldTrailingInset = BeamUi.space4
    val fieldBorder = 1.5.dp
    val fieldBorderStrong = 2.dp

    /** From the label to the box and from the box to the line under it. */
    val fieldGap = BeamUi.space6

    /**
     * The fill of a dialog and of a bottom sheet: white in light, the raised step in dark. Not [BeamSurface.surfaceFloating], which the dropdown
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
