package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R

/**
 * Redesign B type scale (F2 of the Redesign B foundation). Every style exists once, keyed by its
 * `docs/design.md` -> `redesignB.typography` name, and `RedesignBTypeSyncTest` holds this file equal
 * to `design.md`.
 *
 * Since F4a the theme switch (`beamThemeValues`) reads them; a screen gets them only by opting in
 * through the screen registry (Start since step 2 slice 2.1), every other screen keeps `AppTypography`
 * in `Type.kt`, and `RedesignBAdoptionGuardTest` keeps
 * `R.font.bricolage_grotesque` out of every other production file. Values marked `derived (F2)` in
 * `design.md` were not set on the design canvas.
 *
 * Titles (screen-title, display*, headline*, title-large) use Bricolage Grotesque, every other slot
 * Roboto Flex through [AppFontFamily] (wght axis only, as today). Bricolage is one variable file
 * (wght, wdth, opsz): each style gets its own family whose `opsz` is a fixed number equal to the
 * style's nominal size in sp, the same at every font scale. `FontVariation.opticalSizing` is not
 * used: Compose loads `Font(resId)` with the application context's font scale and caches the result
 * without it, so the axis would not follow the scale reliably. `wdth` stays at its default 100.
 */
internal object RedesignBType {
    /** The 40/44 screen title (`screen-title`), not a Material 3 slot. */
    val screenTitle: TextStyle = bricolage(size = 40, lineHeight = 44, weight = 800)

    /** The label of a screen's one decisive action, PostScan's Save (`primary-action-label`), not a Material 3 slot. */
    val primaryActionLabel: TextStyle = bricolage(size = 18, lineHeight = 24, weight = 800)

    /** The label inside an input card, PostScan's name field (`field-label`), not a Material 3 slot. */
    val fieldLabel: TextStyle = roboto(size = 13, lineHeight = 18, weight = 700)

    /** The text typed into the search field (`search-field-text`, Szukaj in B), not a Material 3 slot. */
    val searchFieldText: TextStyle = roboto(size = 17, lineHeight = 24, weight = 600)

    val typography: Typography = Typography(
        displayLarge = bricolage(40, 44, 800),
        displayMedium = bricolage(34, 40, 800),
        displaySmall = bricolage(30, 36, 800),
        headlineLarge = bricolage(26, 32, 800),
        headlineMedium = bricolage(24, 30, 800),
        headlineSmall = bricolage(22, 28, 700),
        titleLarge = bricolage(19, 24, 700),
        titleMedium = roboto(16, 22, 700),
        titleSmall = roboto(15, 20, 700),
        bodyLarge = roboto(16, 24, 400),
        bodyMedium = roboto(15, 22, 400),
        bodySmall = roboto(12, 16, 400),
        labelLarge = roboto(14, 20, 600),
        labelMedium = roboto(13, 18, 600),
        labelSmall = roboto(12, 16, 600)
    )

    private fun roboto(size: Int, lineHeight: Int, weight: Int) = TextStyle(
        fontFamily = AppFontFamily,
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = 0.sp
    )

    private fun bricolage(size: Int, lineHeight: Int, weight: Int) = TextStyle(
        fontFamily = bricolageFamily(size, weight),
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = 0.sp
    )

    @OptIn(ExperimentalTextApi::class)
    private fun bricolageFamily(size: Int, weight: Int) = FontFamily(
        Font(
            resId = R.font.bricolage_grotesque,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.Setting("opsz", size.toFloat())
            )
        )
    )
}
