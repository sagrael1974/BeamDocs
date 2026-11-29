package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.luminance

object BeamColors {
    /**
     * The palette of the design `ScannerAppTheme` provides, in the mode of the current colour scheme
     * (a dark `surface` means dark, so a nested `MaterialTheme` with its own scheme still picks its
     * own mode).
     */
    val current: BeamPalette
        @Composable
        @ReadOnlyComposable
        get() {
            val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            return beamThemeValues(LocalBeamDesign.current, isDark).palette
        }

    /**
     * Palette for chrome drawn on top of a rendered PDF page. The page bitmap is
     * white in both themes, so this chrome must not follow ThemeMode or the design.
     */
    val onPaper: BeamPalette
        get() = BeamPaletteLight
}
