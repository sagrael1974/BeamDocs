package com.rafaelpaula.beamdocs.core.ui.theme

import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * `BeamSurface.groupInset` is `surface` in dark mode and `surfaceLow` in light mode;
 * `groupContainer` is the other one. A fill inside a group must never equal the group,
 * which is how the dark folder icon tile disappeared.
 */
class GroupInsetContrastTest {
    @Test
    fun groupInsetDiffersFromTheGroupFillInBothThemes() {
        assertNotEquals("dark", BeamPaletteDark.surfaceLow, BeamPaletteDark.surface)
        assertNotEquals("light", BeamPaletteLight.surface, BeamPaletteLight.surfaceLow)
    }
}
