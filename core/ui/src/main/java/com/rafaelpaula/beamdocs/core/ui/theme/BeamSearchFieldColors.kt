package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The one colour recipe of a search field, shared by every search surface.
 *
 * `LightModePaletteContractTest` composites each text role over [container] and
 * measures the result, so a faded role fails by its ratio - the placeholder once
 * drew `textTertiary` at 0.78 alpha and read about 3.2:1 in light mode.
 */
@Immutable
data class BeamSearchFieldColors(
    val container: Color,
    val border: Color,
    val focusedBorder: Color,
    val text: Color,
    val placeholder: Color,
    val icon: Color,
    val cursor: Color
)

fun BeamPalette.searchFieldColors(): BeamSearchFieldColors = BeamSearchFieldColors(
    container = surface,
    border = borderSoft,
    focusedBorder = focusedBorder,
    text = text,
    placeholder = textSub,
    icon = textSub,
    cursor = primary
)
