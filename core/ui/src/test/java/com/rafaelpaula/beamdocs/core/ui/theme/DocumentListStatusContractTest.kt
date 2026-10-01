package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The saved-document card and its date headings (PDF list visual polish). Status colours come from
 * the shared warning, overdue and success families rather than card-local hues, and the text roles
 * are card roles, not a smaller global `titleSmall`.
 */
class DocumentListStatusContractTest {

    @Test
    fun deadlineAndFavoriteRolesComeFromTheWarningFamily() {
        assertEquals(WarningContainerLight, BeamPaletteLight.badgeDeadlineContainer)
        assertEquals(WarningLight, BeamPaletteLight.badgeDeadlineContent)

        assertEquals(WarningContainerDark, BeamPaletteDark.badgeDeadlineContainer)
        assertEquals(WarningDark, BeamPaletteDark.badgeDeadlineContent)
    }

    /** The star sits bare on a PDF page, which is paper in both themes, so one warning pair serves both. */
    @Test
    fun theFavoriteStarIsTheSameWarningPairInBothThemes() {
        listOf(BeamPaletteLight, BeamPaletteDark).forEach { palette ->
            assertEquals(WarningDark, palette.favoriteStarFill)
            assertEquals(WarningLight, palette.favoriteStarOutline)
        }
    }

    /**
     * White paper and the light card need the outline, the dark card and placeholder the fill;
     * one of the two reaches 3:1 on each.
     */
    @Test
    fun theBareStarReachesThreeToOneOnPaperCardAndPlaceholder() {
        listOf("light" to BeamPaletteLight, "dark" to BeamPaletteDark).forEach { (mode, palette) ->
            listOf("paper" to Color.White, "placeholder" to palette.surfaceRaised, "card" to palette.surface).forEach { (name, background) ->
                val best = maxOf(contrast(background, palette.favoriteStarFill), contrast(background, palette.favoriteStarOutline))
                assertTrue("$mode favorite star on $name must reach 3.0, was $best", best >= 3.0)
            }
        }
    }

    @Test
    fun statusTextReachesAa() {
        listOf("light" to BeamPaletteLight, "dark" to BeamPaletteDark).forEach { (mode, palette) ->
            assertContrastAtLeast("$mode deadline", palette.badgeDeadlineContainer, palette.badgeDeadlineContent, 4.5)
            assertContrastAtLeast("$mode overdue", palette.overdueContainer, palette.overdueContent, 4.5)
            assertContrastAtLeast("$mode signed copy", palette.surfaceMuted, palette.textSub, 4.5)
        }
    }

    @Test
    fun cardAndHeadingTextRolesMatchTheSpec() {
        assertStyle(BeamDocumentListType.cardTitle, size = 16, lineHeight = 22, weight = FontWeight.Medium)
        assertStyle(BeamDocumentListType.cardMeta, size = 14, lineHeight = 20, weight = FontWeight.Normal)
        assertStyle(BeamDocumentListType.cardStatus, size = 13, lineHeight = 18, weight = FontWeight.Medium)
        assertStyle(BeamDocumentListType.dayHeading, size = 18, lineHeight = 24, weight = FontWeight.Medium)

        // The card owns its title role; the shared Material slot keeps serving other surfaces.
        assertEquals(15.sp, AppTypography.titleSmall.fontSize)
    }

    @Test
    fun dayHeadingOutranksTheCardTitle() {
        assertTrue(BeamDocumentListType.dayHeading.fontSize.value > BeamDocumentListType.cardTitle.fontSize.value)
    }

    private fun assertStyle(
        style: androidx.compose.ui.text.TextStyle,
        size: Int,
        lineHeight: Int,
        weight: FontWeight
    ) {
        assertEquals(size.sp, style.fontSize)
        assertEquals(lineHeight.sp, style.lineHeight)
        assertEquals(weight, style.fontWeight)
    }

    private fun assertContrastAtLeast(name: String, background: Color, foreground: Color, minimum: Double) {
        val ratio = contrast(background, foreground)
        assertTrue("$name contrast must reach $minimum, was $ratio", ratio >= minimum)
    }

    private fun contrast(background: Color, foreground: Color): Double {
        val lighter = maxOf(background.luminance(), foreground.luminance()).toDouble()
        val darker = minOf(background.luminance(), foreground.luminance()).toDouble()
        return (lighter + 0.05) / (darker + 0.05)
    }
}
