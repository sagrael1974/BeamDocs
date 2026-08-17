package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LightModePaletteContractTest {

    @Test
    fun lightModeUsesQuietProfessionalSemanticValues() {
        assertEquals(Color(0xFFF5F7FA), BackgroundLight)
        assertEquals(Color.White, SurfaceLight)
        assertEquals(Color(0xFFF0F3F7), SurfaceMutedLight)
        assertEquals(Color(0xFFD2D9E1), BorderSoftLight)
        assertEquals(Color(0xFFAEB9C6), OutlineLight)
        assertEquals(Color(0xFF2F6F5E), PrimaryLight)
        assertEquals(Color(0xFF275C4F), PrimaryPressedLight)
        assertEquals(Color(0xFFDDEBE6), SelectedSurfaceLight)
        assertEquals(Color(0xFFE8F0EC), PressedSurfaceLight)
        assertEquals(Color(0xFF53627F), SecondaryLight)
        assertEquals(Color(0xFFE4E8F2), SecondaryContainerLight)
        assertEquals(Color(0xFF6F7C8D), TertiaryLight)
        assertEquals(Color(0xFFF3E4CF), WarningContainerLight)
        assertEquals(Color(0xFFF2DADA), ErrorContainerLight)
    }

    @Test
    fun darkModeTokensRemainOnTheApprovedQuietProfessionalPalette() {
        assertEquals(Color(0xFF090D12), BackgroundDark)
        assertEquals(Color(0xFF182130), SurfaceDark)
        assertEquals(Color(0xFF27334A), SurfaceRaisedDark)
        assertEquals(Color(0xFF44526A), BorderSoftDark)
        assertEquals(Color(0xFFF3F6FA), OnSurfaceDark)
        assertEquals(Color(0xFFB6C1D0), OnSurfaceVariantDark)
        assertEquals(Color(0xFF8FC7B8), PrimaryDark)
        assertEquals(Color(0xFFA8B4D6), SecondaryDark)
        assertEquals(Color(0xFFA5B0BE), TertiaryDark)
        assertEquals(Color(0xFFD2A66D), WarningAmber)
        assertEquals(Color(0xFFE08A8A), ErrorRed)
        assertEquals(SecondaryDark, InfoBlue)
    }

    @Test
    fun materialThemeMapsSageSteelNeutralAndInverseRoles() {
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

        assertContrastAtLeast(TertiaryLight, OnTertiaryLight, minimum = 3.0)
        assertContrastAtLeast(TertiaryDark, OnTertiaryDark, minimum = 4.5)
        assertContrastAtLeast(TertiaryContainerLight, OnTertiaryContainerLight, minimum = 4.5)
        assertContrastAtLeast(TertiaryContainerDark, OnTertiaryContainerDark, minimum = 4.5)
    }

    @Test
    fun semanticStatusPairsStaySeparateFromPrimaryAndSecondaryMeaning() {
        assertEquals(PrimaryLight, SuccessLight)
        assertEquals(PrimaryDark, SuccessDark)
        assertNotEquals(SecondaryLight, SuccessLight)
        assertNotEquals(SecondaryDark, SuccessDark)
        assertEquals(SecondaryLight, BadgeProcessingContentLight)
        assertEquals(SecondaryDark, BadgeProcessingContentDark)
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
        assertEquals(0.38f, BeamStateAlpha.DisabledContent)
        assertEquals(0.12f, BeamStateAlpha.DisabledContainer)
    }

    @Test
    fun coreUiRhythmTokensMatchDesignSystemAudit() {
        assertEquals(18.dp, BeamRadius.bottomShell)
        assertEquals(12.dp, BeamRadius.bottomShellInner)
        assertEquals(76.dp, BeamUi.documentCardThumbnailSize)
        assertEquals(8.dp, BeamUi.documentCardVerticalPadding)
        assertEquals(92.dp, BeamUi.documentCardOuterMinHeight)
        assertEquals(70.dp, BeamUi.bottomNavShellHeight)
        assertEquals(88.dp, BeamUi.bottomNavLargeTextShellHeight)
        assertEquals(60.dp, BeamUi.bottomNavSlotHeight)
        assertEquals(78.dp, BeamUi.bottomNavLargeTextSlotHeight)
        assertEquals(18.dp, BeamUi.bottomNavShellRadius)
        assertEquals(12.dp, BeamUi.bottomNavNestedCornerRadius)
        assertEquals(50.dp, BeamUi.bottomNavItemHeight)
        assertEquals(64.dp, BeamUi.bottomNavSelectedItemWidth)
        assertEquals(44.dp, BeamUi.bottomNavSelectedItemHeight)
        assertEquals(58.dp, BeamUi.bottomNavScanSize)
        assertEquals(
            84.dp,
            BeamUi.topLevelScrollableBottomPadding(
                BeamUi.layoutFor(width = 390.dp, fontScale = 1f).adaptivePolicy
            )
        )
        assertEquals(
            126.dp,
            BeamUi.topLevelScrollableBottomPadding(
                BeamUi.layoutFor(width = 390.dp, fontScale = 1.7f).adaptivePolicy
            )
        )
    }

    @Test
    fun darkSurfaceLadderStaysPerceptibleWithoutBorders() {
        val ladder = listOf(
            "background" to BackgroundDark,
            "surface" to SurfaceDark,
            "raised" to SurfaceRaisedDark,
            "highest" to SurfaceHighestDark
        )
        ladder.zipWithNext { (lowerName, lower), (higherName, higher) ->
            assertTrue(
                "$lowerName -> $higherName must stay separable without a border, " +
                    "was ${contrastRatio(lower, higher)}",
                contrastRatio(lower, higher) >= 1.18
            )
        }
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
