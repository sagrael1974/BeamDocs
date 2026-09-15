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
        assertEquals(WarningLight, BeamPaletteLight.badgeFavoriteContent)

        assertEquals(WarningContainerDark, BeamPaletteDark.badgeDeadlineContainer)
        assertEquals(WarningDark, BeamPaletteDark.badgeDeadlineContent)
        assertEquals(WarningDark, BeamPaletteDark.badgeFavoriteContent)
    }

    /** The star badge sits on a PDF page, so it brings the neutral card surface with it. */
    @Test
    fun theFavoriteBadgeContainerIsTheCardSurface() {
        assertEquals(BeamPaletteLight.surface, BeamPaletteLight.badgeFavoriteContainer)
        assertEquals(BeamPaletteDark.surface, BeamPaletteDark.badgeFavoriteContainer)
    }

    @Test
    fun statusTextReachesAaAndTheStarReachesThreeToOneOnItsBadge() {
        listOf("light" to BeamPaletteLight, "dark" to BeamPaletteDark).forEach { (mode, palette) ->
            assertContrastAtLeast("$mode deadline", palette.badgeDeadlineContainer, palette.badgeDeadlineContent, 4.5)
            assertContrastAtLeast("$mode overdue", palette.overdueContainer, palette.overdueContent, 4.5)
            assertContrastAtLeast("$mode signed copy", palette.successCont, palette.onSuccessCont, 4.5)
            assertContrastAtLeast("$mode favorite star", palette.badgeFavoriteContainer, palette.badgeFavoriteContent, 3.0)
        }
    }

    @Test
    fun cardAndHeadingTextRolesMatchTheSpec() {
        assertStyle(BeamDocumentListType.cardTitle, size = 14, lineHeight = 20, weight = FontWeight.SemiBold)
        assertStyle(BeamDocumentListType.cardMeta, size = 12, lineHeight = 16, weight = FontWeight.Normal)
        assertStyle(BeamDocumentListType.cardStatus, size = 12, lineHeight = 16, weight = FontWeight.Medium)
        assertStyle(BeamDocumentListType.dayHeading, size = 13, lineHeight = 18, weight = FontWeight.Medium)

        // The card owns its title role; the shared Material slot keeps serving other surfaces.
        assertEquals(15.sp, AppTypography.titleSmall.fontSize)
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
        val lighter = maxOf(background.luminance(), foreground.luminance()).toDouble()
        val darker = minOf(background.luminance(), foreground.luminance()).toDouble()
        val ratio = (lighter + 0.05) / (darker + 0.05)
        assertTrue("$name contrast must reach $minimum, was $ratio", ratio >= minimum)
    }
}
