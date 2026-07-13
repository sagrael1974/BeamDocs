package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class LightModePaletteContractTest {

    @Test
    fun lightModeUsesSoftPremiumPaperSemanticValues() {
        assertEquals(Color(0xFFF3F3F3), BackgroundLight)
        assertEquals(Color.White, SurfaceLight)
        assertEquals(Color(0xFFF2F6F3), SurfaceMutedLight)
        assertEquals(Color(0xFFE5E9E6), BorderSoftLight)
        assertEquals(Color(0xFFEDF0EE), OutlineLight)
        assertEquals(Color(0xFF176B48), PrimaryLight)
        assertEquals(Color(0xFF12593D), PrimaryPressedLight)
        assertEquals(Color(0xFFE7F4EC), SelectedSurfaceLight)
        assertEquals(Color(0xFFEEF3F0), PressedSurfaceLight)
    }

    @Test
    fun darkModeTokensRemainOnTheApprovedNeutralMintPalette() {
        assertEquals(Color(0xFF121212), BackgroundDark)
        assertEquals(Color(0xFF1C1C1C), SurfaceDark)
        assertEquals(Color(0xFF242424), SurfaceRaisedDark)
        assertEquals(Color(0xFF2E2E2E), BorderSoftDark)
        assertEquals(Color(0xFF76E4B1), PrimaryDark)
        assertEquals(Color(0xFF4BCF91), PrimaryPressedDark)
        assertEquals(Color(0xFF16332A), SelectedSurfaceDark)
    }
}
