package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The four colours of `BeamSnackbarHost`; [action] is used for the action label and its content colour. */
@Immutable
internal data class BeamSnackbarColors(
    val container: Color,
    val message: Color,
    val action: Color,
    val dismiss: Color
)

/**
 * Quiet Professional keeps the floating surface and palette text roles the host always used
 * ([palette] is the design's palette in the same mode); Redesign B reads the `snackbar-*` roles.
 */
internal fun beamSnackbarColors(design: BeamDesign, dark: Boolean, palette: BeamPalette): BeamSnackbarColors =
    when (design) {
        BeamDesign.QuietProfessional -> BeamSnackbarColors(
            container = palette.surfaceRaised,
            message = palette.text,
            action = palette.primary,
            dismiss = palette.textSub
        )
        BeamDesign.RedesignB -> {
            val roles = if (dark) RedesignBColor.dark else RedesignBColor.light
            BeamSnackbarColors(
                container = roles.getValue("snackbar-container"),
                message = roles.getValue("snackbar-message"),
                action = roles.getValue("snackbar-action"),
                dismiss = roles.getValue("snackbar-dismiss")
            )
        }
    }
