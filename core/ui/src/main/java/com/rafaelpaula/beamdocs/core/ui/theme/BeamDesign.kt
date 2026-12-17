package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp

/**
 * The visual design the theme root renders (F4a of the Redesign B foundation). Quiet Professional is
 * the shipped design; Redesign B is the one `docs/design.md` -> Redesign B describes. Only
 * `ScannerAppTheme` takes a value; `RedesignBAdoptionGuardTest` keeps every screen from naming it
 * until a screen slice opts in.
 */
enum class BeamDesign { QuietProfessional, RedesignB }

internal val LocalBeamDesign = staticCompositionLocalOf { BeamDesign.QuietProfessional }

/** The colour scheme, type scale, shapes and palette of one design in one mode. */
@Immutable
internal class BeamThemeValues(
    val colorScheme: ColorScheme,
    val typography: Typography,
    val shapes: Shapes,
    val palette: BeamPalette
)

private val QuietProfessionalLight =
    BeamThemeValues(LightColorScheme, AppTypography, BeamShapes, BeamPaletteLight)
private val QuietProfessionalDark =
    BeamThemeValues(DarkColorScheme, AppTypography, BeamShapes, BeamPaletteDark)
private val RedesignBLight =
    BeamThemeValues(RedesignBLightColorScheme, RedesignBType.typography, RedesignBShapes, RedesignBPaletteLight)
private val RedesignBDark =
    BeamThemeValues(RedesignBDarkColorScheme, RedesignBType.typography, RedesignBShapes, RedesignBPaletteDark)

/** The one place that picks a design's values; the same instances every call. */
internal fun beamThemeValues(design: BeamDesign, dark: Boolean): BeamThemeValues = when (design) {
    BeamDesign.QuietProfessional -> if (dark) QuietProfessionalDark else QuietProfessionalLight
    BeamDesign.RedesignB -> if (dark) RedesignBDark else RedesignBLight
}

/** The screen title style of the design provided here; `BeamType.screenTitle` reads it. */
@Composable
@ReadOnlyComposable
internal fun currentScreenTitleStyle(): TextStyle = when (LocalBeamDesign.current) {
    BeamDesign.QuietProfessional -> BeamScreenTitleStyle
    BeamDesign.RedesignB -> RedesignBType.screenTitle
}

/** The decisive-action label of the design provided here; `BeamType.primaryActionLabel` reads it. */
@Composable
@ReadOnlyComposable
internal fun currentPrimaryActionLabelStyle(): TextStyle = when (LocalBeamDesign.current) {
    BeamDesign.QuietProfessional -> MaterialTheme.typography.labelLarge
    BeamDesign.RedesignB -> RedesignBType.primaryActionLabel
}

/** The in-card field label of the design provided here; `BeamType.fieldLabel` reads it. */
@Composable
@ReadOnlyComposable
internal fun currentFieldLabelStyle(): TextStyle = when (LocalBeamDesign.current) {
    BeamDesign.QuietProfessional -> MaterialTheme.typography.labelMedium
    BeamDesign.RedesignB -> RedesignBType.fieldLabel
}

/** The review card radius of the design provided here; `BeamReviewShapes` reads it. */
@Composable
@ReadOnlyComposable
internal fun currentReviewCardRadius(): Dp = when (LocalBeamDesign.current) {
    BeamDesign.QuietProfessional -> BeamRadius.lg
    BeamDesign.RedesignB -> RedesignBRadius.inputField
}

/** The document row style of the design provided here; `BeamDocumentRowStyle.current` reads it. */
@Composable
@ReadOnlyComposable
internal fun currentDocumentRowStyle(): BeamDocumentRowStyle = when (LocalBeamDesign.current) {
    BeamDesign.QuietProfessional -> BeamDocumentRowStyle.Row
    BeamDesign.RedesignB -> BeamDocumentRowStyle.Card
}

/**
 * Whether the design provided here is Redesign B. Components that lay out differently under it (the
 * root header's reflow) read this, so no component names [BeamDesign] (`RedesignBAdoptionGuardTest`).
 */
@Composable
@ReadOnlyComposable
internal fun isBDesignProvided(): Boolean = LocalBeamDesign.current == BeamDesign.RedesignB

/**
 * The corner of Redesign B's search field: its `search-field` radius, a pill (Szukaj in B). Read by
 * [beamSearchFieldStyle] only, so the B shape stays inside the theme switch.
 */
internal val PillSearchFieldShape: Shape = RoundedCornerShape(RedesignBRadius.searchField)

/** The text of Redesign B's search field, `search-field-text` (17 / 24 / 600); read by [beamSearchFieldStyle] only. */
internal val SearchFieldTextStyleB: TextStyle = RedesignBType.searchFieldText
