package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable

/** The tonal button of the Settings screens: the backup actions and the signature's "replace" (Options in B). */
@Composable
internal fun settingsTonalButtonColors() = settingsPalette().let { palette ->
    ButtonDefaults.filledTonalButtonColors(
        containerColor = palette.primaryCont,
        contentColor = palette.onPrimaryCont
    )
}
