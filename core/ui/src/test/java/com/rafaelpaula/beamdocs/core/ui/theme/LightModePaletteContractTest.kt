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
    fun darkModeTokensRemainOnTheApprovedInkGreenPalette() {
        assertEquals(Color(0xFF0B0D10), BackgroundDark)
        assertEquals(Color(0xFF12161A), SurfaceDark)
        assertEquals(Color(0xFF181D22), SurfaceRaisedDark)
        assertEquals(Color(0xFF252C34), BorderSoftDark)
        assertEquals(Color(0xFFF3F5F7), OnSurfaceDark)
        assertEquals(Color(0xFF9AA3AE), OnSurfaceVariantDark)
        assertEquals(Color(0xFF49D792), PrimaryDark)
        assertEquals(Color(0xFFFFB84D), WarningAmber)
        assertEquals(Color(0xFFFF6A6A), ErrorRed)
        assertEquals(Color(0xFF6EA8FF), InfoBlue)
    }
}
