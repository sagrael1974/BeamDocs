package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
    val cursor: Color,
    /** The circle behind the clear X (Redesign B); null draws the bare X. The X keeps [icon]. */
    val clearCircle: Color?
)

/**
 * [strongRestBorder] draws the field's resting outline in `outline-strong`, so it reaches 3:1 against
 * the page and the field (Redesign B); without it the outline stays the hairline `border-soft`.
 */
fun BeamPalette.searchFieldColors(strongRestBorder: Boolean = false, clearCircle: Boolean = false): BeamSearchFieldColors = BeamSearchFieldColors(
    container = surface,
    border = if (strongRestBorder) outlineStrong else borderSoft,
    focusedBorder = focusedBorder,
    text = text,
    placeholder = textSub,
    icon = textSub,
    cursor = primary,
    clearCircle = surfaceRaised.takeIf { clearCircle }
)

/** The geometry of a search field: its shape, minimum height and outline widths. */
@Immutable
data class BeamSearchFieldGeometry(
    val shape: Shape,
    val minHeight: Dp,
    val border: Dp,
    val focusedBorder: Dp,
    /** The back arrow's size; the clear X has its own (`BeamUi.searchClearIcon`). */
    val backIcon: Dp,
    /** Inner padding before the back arrow's 48 dp target. */
    val startPadding: Dp,
    /** Inner padding after the last 48 dp target (the clear X), which stays inside the field. */
    val endPadding: Dp
)

/** Everything a search field draws with, for the design provided around it. */
@Immutable
data class BeamSearchFieldStyle(
    val colors: BeamSearchFieldColors,
    val geometry: BeamSearchFieldGeometry,
    /** The typed text and the placeholder. */
    val text: TextStyle
)

/**
 * The search field of the provided design (Szukaj in B, 2026-12-17): Redesign B draws a 60 dp pill
 * on `surface` with a 1 dp `outline-strong` outline at rest and a 2 dp `focused-border` outline when
 * focused, its text in `search-field-text` (17 / 600). Quiet Professional keeps its 52 dp field with
 * radius `lg`, hairline outlines and `labelLarge` text.
 */
@Composable
@ReadOnlyComposable
fun beamSearchFieldStyle(): BeamSearchFieldStyle {
    val palette = BeamColors.current
    return if (isBDesignProvided()) {
        BeamSearchFieldStyle(
            // The board draws the back arrow and the X in the text ink; the placeholder stays `text-sub`.
            colors = palette.searchFieldColors(strongRestBorder = true, clearCircle = true).copy(icon = palette.text),
            geometry = BeamSearchFieldGeometry(
                shape = PillSearchFieldShape,
                minHeight = BeamUi.searchFieldMinHeightB,
                border = BeamUi.borderThin,
                focusedBorder = BeamUi.searchFieldFocusedBorderB,
                backIcon = BeamUi.searchFieldBackIconB,
                // The arrow's target starts 24 dp and the text 76 dp from the window edge (16 + 8 + 48 + 4).
                startPadding = BeamUi.space8,
                endPadding = BeamUi.space6
            ),
            text = SearchFieldTextStyleB
        )
    } else {
        BeamSearchFieldStyle(
            colors = palette.searchFieldColors(),
            geometry = BeamSearchFieldGeometry(
                shape = RoundedCornerShape(BeamRadius.lg),
                minHeight = BeamUi.searchFieldMinHeight,
                border = BeamUi.borderHairline,
                focusedBorder = BeamUi.borderHairline,
                backIcon = BeamUi.iconMd,
                startPadding = 0.dp,
                endPadding = BeamUi.space4
            ),
            text = MaterialTheme.typography.labelLarge
        )
    }
}
