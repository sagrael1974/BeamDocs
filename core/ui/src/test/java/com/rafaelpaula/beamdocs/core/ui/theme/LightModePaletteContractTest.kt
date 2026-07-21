package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
        assertEquals(Color(0xFF2E3B7C), SecondaryLight)
        assertEquals(Color(0xFFE2E6F5), SecondaryContainerLight)
        assertEquals(Color(0xFF56625B), TertiaryLight)
        assertEquals(Color(0xFFFFE8B5), WarningContainerLight)
        assertEquals(Color(0xFFFBE5E2), ErrorContainerLight)
    }

    @Test
    fun darkModeTokensRemainOnTheApprovedInkGreenPalette() {
        assertEquals(Color(0xFF0B0D10), BackgroundDark)
        assertEquals(Color(0xFF151A1F), SurfaceDark)
        assertEquals(Color(0xFF20262D), SurfaceRaisedDark)
        assertEquals(Color(0xFF303842), BorderSoftDark)
        assertEquals(Color(0xFFF3F5F7), OnSurfaceDark)
        assertEquals(Color(0xFFBAC4CE), OnSurfaceVariantDark)
        assertEquals(Color(0xFF49D792), PrimaryDark)
        assertEquals(Color(0xFFAEBBFF), SecondaryDark)
        assertEquals(Color(0xFF9EA8B3), TertiaryDark)
        assertEquals(Color(0xFFFFB84D), WarningAmber)
        assertEquals(Color(0xFFFF6A6A), ErrorRed)
        assertEquals(SecondaryDark, InfoBlue)
    }

    @Test
    fun materialThemeMapsMintIndigoNeutralAndInverseRoles() {
        assertEquals(PrimaryLight, LightColorScheme.primary)
        assertEquals(OnPrimaryLight, LightColorScheme.onPrimary)
        assertEquals(PrimaryContainerLight, LightColorScheme.primaryContainer)
        assertEquals(SecondaryLight, LightColorScheme.secondary)
        assertEquals(OnSecondaryLight, LightColorScheme.onSecondary)
        assertEquals(SecondaryContainerLight, LightColorScheme.secondaryContainer)
        assertEquals(TertiaryLight, LightColorScheme.tertiary)
        assertEquals(OnTertiaryLight, LightColorScheme.onTertiary)
        assertEquals(Color.Transparent, LightColorScheme.surfaceTint)
        assertEquals(InverseSurfaceLight, LightColorScheme.inverseSurface)
        assertEquals(InverseOnSurfaceLight, LightColorScheme.inverseOnSurface)
        assertEquals(InversePrimaryLight, LightColorScheme.inversePrimary)

        assertEquals(PrimaryDark, DarkColorScheme.primary)
        assertEquals(OnPrimaryDark, DarkColorScheme.onPrimary)
        assertEquals(PrimaryContainerDark, DarkColorScheme.primaryContainer)
        assertEquals(SecondaryDark, DarkColorScheme.secondary)
        assertEquals(OnSecondaryDark, DarkColorScheme.onSecondary)
        assertEquals(SecondaryContainerDark, DarkColorScheme.secondaryContainer)
        assertEquals(TertiaryDark, DarkColorScheme.tertiary)
        assertEquals(OnTertiaryDark, DarkColorScheme.onTertiary)
        assertEquals(Color.Transparent, DarkColorScheme.surfaceTint)
        assertEquals(InverseSurfaceDark, DarkColorScheme.inverseSurface)
        assertEquals(InverseOnSurfaceDark, DarkColorScheme.inverseOnSurface)
        assertEquals(InversePrimaryDark, DarkColorScheme.inversePrimary)
    }

    @Test
    fun tertiaryIsNeutralFallbackNotWarning() {
        assertNotEquals(WarningLight, TertiaryLight)
        assertNotEquals(WarningContainerLight, TertiaryContainerLight)
        assertNotEquals(WarningDark, TertiaryDark)
        assertNotEquals(WarningContainerDark, TertiaryContainerDark)

        assertContrastAtLeast(TertiaryLight, OnTertiaryLight, minimum = 4.5)
        assertContrastAtLeast(TertiaryDark, OnTertiaryDark, minimum = 4.5)
        assertContrastAtLeast(TertiaryContainerLight, OnTertiaryContainerLight, minimum = 4.5)
        assertContrastAtLeast(TertiaryContainerDark, OnTertiaryContainerDark, minimum = 4.5)
    }

    @Test
    fun semanticStatusPairsStaySeparateFromPrimaryAndSecondaryMeaning() {
        assertEquals(PrimaryDark, SuccessDark)
        assertNotEquals(SecondaryLight, SuccessLight)
        assertNotEquals(SecondaryDark, SuccessDark)
        assertEquals(SecondaryLight, ProcessingLight)
        assertEquals(SecondaryDark, ProcessingDark)
        assertNotEquals(WarningLight, SecondaryLight)
        assertNotEquals(WarningDark, SecondaryDark)

        assertContrastAtLeast(SuccessContainerLight, OnSuccessContainerLight, minimum = 4.5)
        assertContrastAtLeast(SuccessContainerDark, OnSuccessContainerDark, minimum = 4.5)
        assertContrastAtLeast(WarningContainerLight, OnWarningContainerLight, minimum = 4.5)
        assertContrastAtLeast(WarningContainerDark, OnWarningContainerDark, minimum = 4.5)
        assertContrastAtLeast(ErrorContainerLight, OnErrorContainerLight, minimum = 4.5)
        assertContrastAtLeast(ErrorContainerDark, OnErrorContainerDark, minimum = 4.5)
    }

    @Test
    fun primarySecondaryTextIconAndStructurePairsKeepAccessibleContrast() {
        assertContrastAtLeast(BackgroundLight, OnSurfaceLight, minimum = 4.5)
        assertContrastAtLeast(BackgroundLight, OnSurfaceVariantLight, minimum = 4.5)
        assertContrastAtLeast(BackgroundLight, TextMutedLight, minimum = 4.5)
        assertContrastAtLeast(BackgroundLight, PrimaryLight, minimum = 3.0)
        assertContrastAtLeast(PrimaryContainerLight, PrimaryLight, minimum = 3.0)
        assertContrastAtLeast(SelectedContainerLight, OnSelectedContainerLight, minimum = 4.5)
        assertContrastAtLeast(SecondaryContainerLight, OnSecondaryContainerLight, minimum = 4.5)

        assertContrastAtLeast(BackgroundDark, OnSurfaceDark, minimum = 4.5)
        assertContrastAtLeast(BackgroundDark, OnSurfaceVariantDark, minimum = 4.5)
        assertContrastAtLeast(BackgroundDark, TextMutedDark, minimum = 4.5)
        assertContrastAtLeast(BackgroundDark, PrimaryDark, minimum = 3.0)
        assertContrastAtLeast(PrimaryContainerDark, PrimaryDark, minimum = 3.0)
        assertContrastAtLeast(SelectedContainerDark, OnSelectedContainerDark, minimum = 4.5)
        assertContrastAtLeast(SecondaryContainerDark, OnSecondaryContainerDark, minimum = 4.5)

        assertContrastAtLeast(BorderSoftLight, BackgroundLight, minimum = 1.1)
        assertContrastAtLeast(OutlineStrongDark, BackgroundDark, minimum = 2.0)
    }

    @Test
    fun stateAlphaContractUsesNamedValues() {
        assertEquals(0.12f, BeamStateAlpha.Pressed)
        assertEquals(0.12f, BeamStateAlpha.Focused)
        assertEquals(0.16f, BeamStateAlpha.Selected)
        assertEquals(0.38f, BeamStateAlpha.DisabledContent)
        assertEquals(0.12f, BeamStateAlpha.DisabledContainer)
        assertEquals(0.60f, BeamStateAlpha.ModalScrim)
    }

    private fun assertContrastAtLeast(background: Color, foreground: Color, minimum: Double) {
        val actual = contrastRatio(background, foreground)
        assertTrue("Expected contrast >= $minimum but was $actual", actual >= minimum)
    }

    private fun contrastRatio(first: Color, second: Color): Double {
        val lighter = maxOf(first.luminance(), second.luminance()).toDouble()
        val darker = minOf(first.luminance(), second.luminance()).toDouble()
        return (lighter + 0.05) / (darker + 0.05)
    }
}
