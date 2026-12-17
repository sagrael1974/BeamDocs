package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        assertEquals(16.dp, BeamUi.documentCardRadius)
        assertEquals(80.dp, BeamUi.documentCardThumbnailSize)
        assertEquals(8.dp, BeamUi.documentCardVerticalPadding)
        assertEquals(96.dp, BeamUi.documentCardOuterMinHeight)
        // The row inside the card must not push the card past its outer minimum.
        assertEquals(
            BeamUi.documentCardOuterMinHeight,
            BeamUi.documentRowMinHeight + BeamUi.documentCardVerticalPadding * 2
        )
        assertEquals(70.dp, BeamUi.bottomNavShellHeight)
        assertEquals(88.dp, BeamUi.bottomNavLargeTextShellHeight)
        assertEquals(60.dp, BeamUi.bottomNavSlotHeight)
        assertEquals(78.dp, BeamUi.bottomNavLargeTextSlotHeight)
        assertEquals(18.dp, BeamUi.bottomNavShellRadius)
        assertEquals(50.dp, BeamUi.bottomNavItemHeight)
        assertEquals(64.dp, BeamUi.bottomNavSelectedItemWidth)
        assertEquals(44.dp, BeamUi.bottomNavSelectedItemHeight)
        assertEquals(48.dp, BeamUi.bottomNavScanActionHeight)
        // Destinations end above the tabs; lists clear floating Scan (48 + 16) plus a 24 dp gap.
        assertEquals(88.dp, BeamUi.topLevelBottomShellListPadding)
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

    /**
     * Material derives the container ladder from its own baseline palette when a
     * scheme leaves those roles unset, so every component that takes the default
     * container - AlertDialog, DatePickerDialog, TimePicker, the default
     * ModalBottomSheet and the default Card - rendered lavender beside the
     * hand-coloured Beam surfaces. The ladder is pinned rank for rank here.
     */
    @Test
    fun materialSurfaceContainerRolesMapOntoTheBeamSurfaceLadder() {
        assertEquals(SurfaceLowestLight, LightColorScheme.surfaceContainerLowest)
        assertEquals(SurfaceLowLight, LightColorScheme.surfaceContainerLow)
        assertEquals(SurfaceLight, LightColorScheme.surfaceContainer)
        assertEquals(SurfaceHighLight, LightColorScheme.surfaceContainerHigh)
        assertEquals(SurfaceHighestLight, LightColorScheme.surfaceContainerHighest)
        assertEquals(SurfaceHighestLight, LightColorScheme.surfaceDim)
        assertEquals(SurfaceLowestLight, LightColorScheme.surfaceBright)

        assertEquals(SurfaceLowestDark, DarkColorScheme.surfaceContainerLowest)
        assertEquals(SurfaceLowDark, DarkColorScheme.surfaceContainerLow)
        assertEquals(SurfaceDark, DarkColorScheme.surfaceContainer)
        assertEquals(SurfaceHighDark, DarkColorScheme.surfaceContainerHigh)
        assertEquals(SurfaceHighestDark, DarkColorScheme.surfaceContainerHighest)
        assertEquals(SurfaceLowestDark, DarkColorScheme.surfaceDim)
        assertEquals(SurfaceHighestDark, DarkColorScheme.surfaceBright)
    }

    /**
     * The regression this slice fixes: dropping the mapping puts every default
     * container back on Material's baseline palette. Comparing against a scheme
     * built with those roles unset is what actually fails when that happens - an
     * assertion phrased against our own token would still pass.
     */
    @Test
    fun noSurfaceRoleFallsBackToTheMaterialBaselinePalette() {
        val materialLight = lightColorScheme()
        val materialDark = darkColorScheme()

        listOf<Pair<String, Pair<Color, Color>>>(
        // Material's baseline light `surfaceContainerLowest` is pure white too, so
        // that one role cannot tell a mapped scheme from an unmapped one.
            "surfaceContainerLow" to (LightColorScheme.surfaceContainerLow to materialLight.surfaceContainerLow),
            "surfaceContainer" to (LightColorScheme.surfaceContainer to materialLight.surfaceContainer),
            "surfaceContainerHigh" to (LightColorScheme.surfaceContainerHigh to materialLight.surfaceContainerHigh),
            "surfaceContainerHighest" to (LightColorScheme.surfaceContainerHighest to materialLight.surfaceContainerHighest),
            "surfaceDim" to (LightColorScheme.surfaceDim to materialLight.surfaceDim),
            "surfaceBright" to (LightColorScheme.surfaceBright to materialLight.surfaceBright)
        ).forEach { (role, values) ->
            assertNotEquals("Light $role still takes the Material baseline value.", values.second, values.first)
        }

        listOf<Pair<String, Pair<Color, Color>>>(
            "surfaceContainerLowest" to (DarkColorScheme.surfaceContainerLowest to materialDark.surfaceContainerLowest),
            "surfaceContainerLow" to (DarkColorScheme.surfaceContainerLow to materialDark.surfaceContainerLow),
            "surfaceContainer" to (DarkColorScheme.surfaceContainer to materialDark.surfaceContainer),
            "surfaceContainerHigh" to (DarkColorScheme.surfaceContainerHigh to materialDark.surfaceContainerHigh),
            "surfaceContainerHighest" to (DarkColorScheme.surfaceContainerHighest to materialDark.surfaceContainerHighest),
            "surfaceDim" to (DarkColorScheme.surfaceDim to materialDark.surfaceDim),
            "surfaceBright" to (DarkColorScheme.surfaceBright to materialDark.surfaceBright)
        ).forEach { (role, values) ->
            assertNotEquals("Dark $role still takes the Material baseline value.", values.second, values.first)
        }
    }

    /**
     * Text drawn on a default dialog, picker or menu has to stay readable, and the
     * ladder step a panel sits on has to stay separable from the panel it covers.
     */
    @Test
    fun mappedContainerRolesStayReadableAndSeparable() {
        assertContrastAtLeast(LightColorScheme.surfaceContainerHigh, OnSurfaceLight, minimum = 4.5)
        assertContrastAtLeast(LightColorScheme.surfaceContainerHigh, OnSurfaceVariantLight, minimum = 4.5)
        assertContrastAtLeast(LightColorScheme.surfaceContainerLow, OnSurfaceLight, minimum = 4.5)
        assertContrastAtLeast(LightColorScheme.surfaceContainerLow, OnSurfaceVariantLight, minimum = 4.5)
        assertContrastAtLeast(DarkColorScheme.surfaceContainerHigh, OnSurfaceDark, minimum = 4.5)
        assertContrastAtLeast(DarkColorScheme.surfaceContainerHigh, OnSurfaceVariantDark, minimum = 4.5)
        assertContrastAtLeast(DarkColorScheme.surfaceContainerLow, OnSurfaceDark, minimum = 4.5)
        assertContrastAtLeast(DarkColorScheme.surfaceContainerLow, OnSurfaceVariantDark, minimum = 4.5)

        assertTrue(
            "A default dialog must stay separable from the page behind it, was " +
                contrastRatio(BackgroundLight, LightColorScheme.surfaceContainerHigh),
            contrastRatio(BackgroundLight, LightColorScheme.surfaceContainerHigh) >= 1.05
        )
        assertTrue(
            "A default dialog must stay separable from the page behind it, was " +
                contrastRatio(BackgroundDark, DarkColorScheme.surfaceContainerHigh),
            contrastRatio(BackgroundDark, DarkColorScheme.surfaceContainerHigh) >= 1.18
        )
    }

    /**
     * Section and subsection headers must stay two distinct roles, or a screen
     * flattens into one uniform run of titles.
     */
    @Test
    fun sectionAndSubsectionHeaderRolesStayDistinct() {
        assertEquals(20.sp, AppTypography.titleLarge.fontSize)
        assertEquals(16.sp, AppTypography.titleMedium.fontSize)
        assertNotEquals(AppTypography.titleLarge.fontSize, AppTypography.titleMedium.fontSize)
    }
    /**
     * Audit item A05. The document list drew its empty-state instruction, its
     * organization hint and its OCR hint through `onSurfaceVariant` at 0.7/0.78
     * alpha. Alpha is applied to the composited result, not to the role, so the
     * measured ratio is what a reader actually gets - and it fell under 4.5:1 in
     * light mode on both surfaces those texts sit on. The values are kept here
     * with the reviewed state so a future alpha cannot be re-added as a guess.
     */
    @Test
    fun helperTextOnListSurfacesStaysReadableWithoutAlpha() {
        val listSurfaces = listOf(
            "app background" to BackgroundLight,
            "organization hint" to SurfaceLowLight
        )

        listSurfaces.forEach { (name, background) ->
            val opaque = contrastRatio(background, OnSurfaceVariantLight)
            assertTrue(
                "Helper text on the $name must reach 4.5:1, was $opaque",
                opaque >= 4.5
            )
            listOf(0.7f, 0.78f).forEach { alpha ->
                val faded = contrastRatio(background, OnSurfaceVariantLight.copy(alpha = alpha).compositeOver(background))
                assertTrue(
                    "Alpha $alpha on the $name drops helper text to $faded; it is not an allowed treatment",
                    faded < 4.5
                )
            }
        }

        assertTrue(
            "Dark helper text must stay readable too",
            contrastRatio(SurfaceLowDark, OnSurfaceVariantDark) >= 4.5
        )
    }

    /**
     * Slice 9. Every search surface reads [searchFieldColors]. Its placeholder used to
     * draw `textTertiary` at 0.78 alpha, about 3.2:1 in light mode. Each role is
     * composited over the field container and the result is measured, so any alpha -
     * not only the old one - fails here.
     */
    @Test
    fun searchFieldContentStaysReadableOnItsContainer() {
        listOf("light" to BeamPaletteLight, "dark" to BeamPaletteDark).forEach { (mode, palette) ->
            val colors = palette.searchFieldColors()
            assertTrue(
                "The $mode search field container must be opaque, was alpha ${colors.container.alpha}",
                colors.container.alpha == 1f
            )
            listOf("text" to colors.text, "placeholder" to colors.placeholder).forEach { (role, color) ->
                val ratio = contrastRatio(colors.container, color.compositeOver(colors.container))
                assertTrue("Search $role in $mode mode must reach 4.5:1, was $ratio", ratio >= 4.5)
            }
            val iconRatio = contrastRatio(colors.container, colors.icon.compositeOver(colors.container))
            assertTrue("Search icons in $mode mode must reach 3:1, was $iconRatio", iconRatio >= 3.0)
        }
    }

    /**
     * 2026-10-09: Smart suggestions carry their own Iris mark. Its label and `Review` cue
     * are text on the card surface (4.5:1); the sparkle sits on the `smartCont` tile
     * (3:1); and the tile must stay a hue, not just Steel renamed.
     */
    @Test
    fun smartIrisMarkStaysReadableAndDistinctFromSteel() {
        listOf("light" to BeamPaletteLight, "dark" to BeamPaletteDark).forEach { (mode, palette) ->
            val text = contrastRatio(palette.surface, palette.smart)
            assertTrue("Smart text in $mode mode must reach 4.5:1 on surface, was $text", text >= 4.5)
            val icon = contrastRatio(palette.smartCont, palette.smart)
            assertTrue("The Smart sparkle in $mode mode must reach 3:1 on its tile, was $icon", icon >= 3.0)
            assertNotEquals("Smart must not fall back to Steel in $mode mode", palette.secondary, palette.smart)
            assertNotEquals("The Smart tile must not fall back to Steel in $mode mode", palette.secondaryCont, palette.smartCont)
        }
    }

    private fun assertContrastAtLeast(background: Color, foreground: Color, minimum: Double) {
        val actual = contrastRatio(background, foreground)
        assertTrue("Expected contrast >= $minimum but was $actual", actual >= minimum)
    }

    /**
     * Redesign B's search field (Szukaj in B, P2-AC2, SR-10): both outlines reach 3:1 against the
     * page and the field, and the clear X reaches 3:1 on its visible circle, light and dark.
     */
    @Test
    fun redesignBSearchFieldOutlinesAndClearXReachThreeToOne() {
        listOf("light" to RedesignBPaletteLight, "dark" to RedesignBPaletteDark).forEach { (mode, palette) ->
            val colors = palette.searchFieldColors(strongRestBorder = true, clearCircle = true)
            val circle = requireNotNull(colors.clearCircle)
            listOf("rest" to colors.border, "focused" to colors.focusedBorder).forEach { (state, border) ->
                listOf("page" to palette.bg, "field" to colors.container).forEach { (against, color) ->
                    val ratio = contrastRatio(color, border.compositeOver(color))
                    assertTrue("B $state outline vs $against in $mode must reach 3:1, was $ratio", ratio >= 3.0)
                }
            }
            val xRatio = contrastRatio(circle, colors.icon.compositeOver(circle))
            assertTrue("B clear X on its circle in $mode must reach 3:1, was $xRatio", xRatio >= 3.0)
            listOf("text" to colors.text, "placeholder" to colors.placeholder).forEach { (role, color) ->
                val ratio = contrastRatio(colors.container, color.compositeOver(colors.container))
                assertTrue("B search $role in $mode must reach 4.5:1, was $ratio", ratio >= 4.5)
            }
        }
    }

    private fun contrastRatio(first: Color, second: Color): Double {
        val lighter = maxOf(first.luminance(), second.luminance()).toDouble()
        val darker = minOf(first.luminance(), second.luminance()).toDouble()
        return (lighter + 0.05) / (darker + 0.05)
    }
}
