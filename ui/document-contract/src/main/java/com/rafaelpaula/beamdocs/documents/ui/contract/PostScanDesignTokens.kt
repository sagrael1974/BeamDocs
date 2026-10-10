package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors

@Immutable
data class PostScanPalette(
    val bg: Color,
    val surface: Color,
    val surfaceVar: Color,
    val borderSoft: Color,
    val focusedBorder: Color,
    val text: Color,
    val textSub: Color,
    val textMuted: Color,
    val textTertiary: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryCont: Color,
    val onPrimaryCont: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryCont: Color,
    val onSecondaryCont: Color,
    val smart: Color,
    val smartCont: Color,
    val success: Color,
    val successCont: Color,
    val danger: Color,
    val dangerCont: Color,
    val previewOverlay: Color,
    val onPreviewOverlay: Color,
    val smartSuggestionBorder: Color
)

@Composable
fun postScanPalette(): PostScanPalette {
    val beam = BeamColors.current
    return PostScanPalette(
        bg = beam.bg,
        surface = beam.surface,
        surfaceVar = beam.surfaceVar,
        borderSoft = beam.borderSoft,
        focusedBorder = beam.focusedBorder,
        text = beam.text,
        textSub = beam.textSub,
        textMuted = beam.textMuted,
        textTertiary = beam.textTertiary,
        primary = beam.primary,
        onPrimary = beam.onPrimary,
        primaryCont = beam.primaryCont,
        onPrimaryCont = beam.onPrimaryCont,
        secondary = beam.secondary,
        onSecondary = beam.onSecondary,
        secondaryCont = beam.secondaryCont,
        onSecondaryCont = beam.onSecondaryCont,
        smart = beam.smart,
        smartCont = beam.smartCont,
        success = beam.success,
        successCont = beam.successCont,
        danger = beam.danger,
        dangerCont = beam.dangerCont,
        previewOverlay = beam.previewOverlay,
        onPreviewOverlay = beam.onPreviewOverlay,
        smartSuggestionBorder = beam.smartSuggestionBorder
    )
}
