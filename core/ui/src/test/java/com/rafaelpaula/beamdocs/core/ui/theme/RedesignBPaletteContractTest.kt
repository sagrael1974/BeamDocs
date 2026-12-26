package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrast contract of the Redesign B colour roles (AC3), both modes. A pair names the foreground
 * role, the background role and the floor; the floors come from `BeamDocs_UI_System.md` ->
 * Redesign B contrast rules. A role that is not on this list or in [exceptions] has no contract yet.
 */
class RedesignBPaletteContractTest {

    private data class ContrastPair(
        val name: String,
        val foreground: String,
        val background: String,
        val floor: Double,
        val onlyMode: String? = null
    )

    private data class Waiver(
        val name: String,
        val mode: String,
        val foreground: String,
        val background: String,
        val floor: Double,
        val cue: String
    )

    private val pairs = listOf<ContrastPair>(
        // Text on the page and on cards (4.5).
        *textOn("on-surface"), *textOn("text-sub"),
        ContrastPair("text-muted on background", "text-muted", "background", 4.5),
        ContrastPair("text-muted on surface-low", "text-muted", "surface-low", 4.5),
        ContrastPair("text-muted on surface-high", "text-muted", "surface-high", 4.5),
        ContrastPair("primary label on background", "primary-label", "background", 4.5),
        ContrastPair("primary label on surface", "primary-label", "surface", 4.5),
        // Filled actions: primary, error, tonal.
        ContrastPair("on-primary on primary", "on-primary", "primary", 4.5),
        ContrastPair("on-error on error", "on-error", "error", 4.5),
        ContrastPair("on-primary-container on primary-container", "on-primary-container", "primary-container", 4.5),
        ContrastPair("on-secondary-container on secondary-container", "on-secondary-container", "secondary-container", 4.5),
        // Roles the F1 foundation also checked: secondary, success, warning, deadline and the home tiles.
        ContrastPair("secondary on background", "secondary", "background", 4.5),
        ContrastPair("on-secondary on secondary", "on-secondary", "secondary", 4.5),
        ContrastPair("success on background", "success", "background", 4.5),
        ContrastPair("success on surface", "success", "surface", 4.5),
        ContrastPair("on-success on success", "on-success", "success", 4.5),
        ContrastPair("on-success-container on success-container", "on-success-container", "success-container", 4.5),
        ContrastPair("warning on background", "warning", "background", 4.5),
        ContrastPair("warning on surface", "warning", "surface", 4.5),
        ContrastPair("on-warning-container on warning-container", "on-warning-container", "warning-container", 4.5),
        ContrastPair("deadline text on background", "badge-deadline-content", "background", 4.5),
        ContrastPair("deadline text on surface", "badge-deadline-content", "surface", 4.5),
        ContrastPair("on-error-container on error-container", "on-error-container", "error-container", 4.5),
        ContrastPair("last-scan tile content on its tile", "last-scan-tile-content", "last-scan-tile-container", 4.5),
        ContrastPair("favorites counter content on its counter", "favorites-counter-content", "favorites-counter-container", 4.5),
        // The privacy screen's hero card (Options in B, P3): both texts on the card, the shield on its tile.
        ContrastPair("privacy hero title on its card", "privacy-hero-title", "privacy-hero-container", 4.5),
        ContrastPair("privacy hero body on its card", "privacy-hero-body", "privacy-hero-container", 4.5),
        ContrastPair("privacy hero shield on its tile", "on-primary-container", "privacy-hero-tile", 3.0),
        // The App Lock gate (Options in B, C1); the disabled label has no AA floor but must stay readable.
        ContrastPair("lock gate title", "lock-gate-title", "lock-gate-background", 4.5),
        ContrastPair("lock gate body", "lock-gate-body", "lock-gate-background", 4.5),
        ContrastPair("lock gate icon", "lock-gate-icon", "lock-gate-background", 3.0),
        ContrastPair("lock gate button label", "lock-gate-button-content", "lock-gate-button-container", 4.5),
        ContrastPair("lock gate button on the gate", "lock-gate-button-container", "lock-gate-background", 3.0),
        ContrastPair("lock gate disabled label", "lock-gate-disabled-content", "lock-gate-tile", 3.0),
        // The selection bar's icons and labels on its pill (slice 2.3b; measured 13.45:1 light, 12.23:1 dark).
        ContrastPair("selection bar ink on its pill", "selection-bar-content", "bottom-nav-container", 4.5),
        ContrastPair("FAB content on FAB", "fab-content", "fab-container", 3.0),
        // Snackbar roles on the B snackbar container (the host reads them in F4).
        ContrastPair("snackbar message", "snackbar-message", "snackbar-container", 4.5),
        ContrastPair("snackbar action", "snackbar-action", "snackbar-container", 4.5),
        ContrastPair("snackbar dismiss icon", "snackbar-dismiss", "snackbar-container", 3.0),
        // Overdue: bare text on the page and the card, pill ink on the pill.
        ContrastPair("overdue text on background", "overdue-content", "background", 4.5),
        ContrastPair("overdue text on surface", "overdue-content", "surface", 4.5),
        ContrastPair("overdue pill ink on pill", "overdue-pill-content", "overdue-pill-container", 4.5),
        // Smart: label ink on the B card and review surfaces, sparkle on its tile.
        ContrastPair("smart on background", "smart", "background", 4.5),
        ContrastPair("smart on surface", "smart", "surface", 4.5),
        ContrastPair("smart on surface-low", "smart", "surface-low", 4.5),
        ContrastPair("smart on surface-high", "smart", "surface-high", 4.5),
        ContrastPair("smart sparkle on its tile", "smart", "smart-container", 3.0),
        // The favourite star on the document-row surfaces (DocumentCardMeta): outline on light, fill on dark.
        ContrastPair("star outline on surface", "favorite-star-outline", "surface", 3.0, "light"),
        ContrastPair("star outline on surface-low", "favorite-star-outline", "surface-low", 3.0, "light"),
        ContrastPair("star fill on surface", "favorite-star-fill", "surface", 3.0, "dark"),
        ContrastPair("star fill on surface-low", "favorite-star-fill", "surface-low", 3.0, "dark"),
        // Bottom-sheet drag handle (outlineStrong) on the sheet surface; outlines and borders.
        ContrastPair("drag handle on surface", "outline-strong", "surface", 3.0),
        ContrastPair("drag handle on the dark sheet", "outline-strong", "surface-raised", 3.0, "dark"),
        ContrastPair("outlined-button outline on background", "outline-strong", "background", 3.0),
        ContrastPair("PostScan session Discard outline on background", "outline-strong", "background", 3.0),
        // The sheet's fill is `surface` in light and `surface-raised` in dark: its text, its error row,
        // the Smart sheet's Reject outline and the selected folder row's check.
        ContrastPair("Smart sheet Reject outline on the light sheet", "outline-strong", "surface", 3.0, "light"),
        ContrastPair("Smart sheet Reject outline on the dark sheet", "outline-strong", "surface-raised", 3.0, "dark"),
        ContrastPair("text-sub on the dark sheet", "text-sub", "surface-raised", 4.5, "dark"),
        ContrastPair("error text on the light sheet", "error", "surface", 4.5, "light"),
        ContrastPair("error text on the dark sheet", "error", "surface-raised", 4.5, "dark"),
        ContrastPair("check on the selected folder row", "primary-label", "primary-container", 3.0),
        ContrastPair("text-field border unfocused on surface", "outline-strong", "surface", 3.0),
        ContrastPair("text-field border focused on surface", "focused-border", "surface", 3.0),
        ContrastPair("text-field border error on surface", "error", "surface", 3.0),
        // Bottom navigation: selected icon on its indicator (3.0), labels on the bar (4.5).
        ContrastPair("selected nav icon on indicator", "bottom-nav-selected-content", "bottom-nav-selected-container", 3.0),
        ContrastPair("selected nav label on bar", "bottom-nav-selected-content", "bottom-nav-container", 4.5),
        ContrastPair("unselected nav label on bar", "bottom-nav-content", "bottom-nav-container", 4.5)
    )

    private val exceptions = listOf(
        Waiver("disabled text", "light", "text-disabled", "surface", 4.5, "a disabled control also shows its state by shape and enabled neighbours"),
        Waiver("disabled text", "dark", "text-disabled", "surface", 4.5, "a disabled control also shows its state by shape and enabled neighbours"),
        Waiver("overdue card outline", "light", "overdue-card-outline", "surface", 3.0, "secondary cue: the overdue pill and bare text carry the state"),
        Waiver("default decorative outline", "light", "outline", "surface", 3.0, "decorative: cards are separated by tonal change and shape"),
        Waiver("default decorative outline", "dark", "outline", "surface", 3.0, "decorative: cards are separated by tonal change and shape")
    )

    @Test
    fun everyPairReachesItsFloorInBothModes() {
        val failures = MODES.flatMap { (mode, tokens) ->
            pairs.filter { it.appliesTo(mode) }.mapNotNull { pair ->
                val ratio = contrast(tokens.getValue(pair.background), tokens.getValue(pair.foreground))
                "$mode ${pair.name} (${pair.foreground} on ${pair.background}): $ratio < ${pair.floor}".takeIf { ratio < pair.floor }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun theLightPrivacyHeroBodyIsTheTonalContainerColour() {
        val light = RedesignBColor.light
        assertEquals(light.getValue("primary-container"), light.getValue("privacy-hero-body"))
    }

    @Test
    fun theLockGateLooksTheSameInLightAndDark() {
        val (light, dark) = listOf(RedesignBColor.light, RedesignBColor.dark)
            .map { tokens -> tokens.filterKeys { it.startsWith("lock-gate-") } }
        assertEquals(8, light.size)
        assertEquals(light, dark)
        assertEquals("the brand navy", RedesignBColor.light.getValue("scrim"), light.getValue("lock-gate-background"))
    }

    @Test
    fun everyFolderInkReachesAaOnItsContainer() {
        val failures = listOf("light" to RedesignBColor.folderLight, "dark" to RedesignBColor.folderDark).flatMap { (mode, folders) ->
            folders.mapNotNull { (name, pair) ->
                val ratio = contrast(pair.first, pair.second)
                "$mode folder $name: $ratio < 4.5".takeIf { ratio < 4.5 }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
        assertTrue("seven folders per mode", RedesignBColor.folderLight.size == 7 && RedesignBColor.folderDark.size == 7)
    }

    @Test
    fun theDarkSurfaceLadderKeepsAtLeastOnePointZeroSevenPerStep() {
        val dark = RedesignBColor.dark
        listOf("background" to "surface", "surface" to "surface-high", "surface-high" to "surface-highest").forEach { (lower, upper) ->
            val ratio = contrast(dark.getValue(lower), dark.getValue(upper))
            assertTrue("dark $lower -> $upper step is $ratio, below 1.07", ratio >= 1.07)
        }
    }

    @Test
    fun theSmartInkIsNotTheSecondaryInk() {
        MODES.forEach { (mode, tokens) ->
            assertNotEquals("$mode smart ink must differ from secondary ink", tokens.getValue("secondary"), tokens.getValue("smart"))
        }
    }

    @Test
    fun theListedExceptionsAreStillBelowTheirFloor() {
        val tokensByMode = MODES.toMap()
        exceptions.forEach { exception ->
            val tokens = tokensByMode.getValue(exception.mode)
            val ratio = contrast(tokens.getValue(exception.background), tokens.getValue(exception.foreground))
            assertTrue("${exception.mode} ${exception.name} now reaches ${exception.floor} ($ratio): drop the exception", ratio < exception.floor)
            assertTrue("${exception.name} needs a cue", exception.cue.isNotBlank())
        }
    }

    /** The dark sheet edge over the scrim is an exception too: the cue is the sheet shape and its drag handle. */
    @Test
    fun theDarkSheetEdgeOverTheScrimIsBelowThreeAndTheLightOneIsNot() {
        val dark = RedesignBColor.dark
        val scrimmedDark = dark.getValue("scrim").copy(alpha = RedesignBColor.ModalScrimAlphaDark).compositeOver(dark.getValue("surface"))
        assertTrue("dark sheet edge over scrim", contrast(dark.getValue("surface-high"), scrimmedDark) < 3.0)
        val light = RedesignBColor.light
        val scrimmedLight = light.getValue("scrim").copy(alpha = RedesignBColor.ModalScrimAlphaLight).compositeOver(light.getValue("surface"))
        assertTrue("light sheet edge over scrim", contrast(light.getValue("surface"), scrimmedLight) >= 3.0)
    }

    private fun ContrastPair.appliesTo(mode: String): Boolean = onlyMode == null || onlyMode == mode

    private fun textOn(role: String): Array<ContrastPair> =
        listOf("background", "surface", "surface-high").map { ContrastPair("$role on $it", role, it, 4.5) }.toTypedArray()

    private fun contrast(background: Color, foreground: Color): Double {
        val lighter = maxOf(background.luminance(), foreground.luminance()).toDouble()
        val darker = minOf(background.luminance(), foreground.luminance()).toDouble()
        return (lighter + 0.05) / (darker + 0.05)
    }

    private companion object {
        val MODES = listOf("light" to RedesignBColor.light, "dark" to RedesignBColor.dark)
    }
}
