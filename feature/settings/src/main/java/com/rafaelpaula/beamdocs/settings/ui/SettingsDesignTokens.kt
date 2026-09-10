package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors

@Immutable
internal data class SettingsPalette(
    val isDark: Boolean,
    val bg: Color,
    /** Grouped sections and the Pro card: the tonal surface Foldery uses for its groups. */
    val surfaceLow: Color,
    val surface: Color,
    val surfaceVar: Color,
    val surfaceMuted: Color,
    val borderSoft: Color,
    val text: Color,
    val textSub: Color,
    val textMuted: Color,
    val textTertiary: Color,
    val iconSecondary: Color,
    val divider: Color,
    val primary: Color,
    val primaryCont: Color,
    val onPrimaryCont: Color,
    val onPrimary: Color,
    val outlineStrong: Color,
    val pro: Color,
    val proCont: Color,
    val onPro: Color,
    val danger: Color,
    val dangerCont: Color
)

@Composable
internal fun settingsPalette(): SettingsPalette {
    val beam = BeamColors.current
    return SettingsPalette(
        isDark = beam.isDark,
        bg = beam.bg,
        surfaceLow = beam.surfaceLow,
        surface = beam.surface,
        surfaceVar = beam.surfaceVar,
        surfaceMuted = beam.surfaceMuted,
        borderSoft = beam.borderSoft,
        text = beam.text,
        textSub = beam.textSub,
        textMuted = beam.textMuted,
        textTertiary = beam.textTertiary,
        iconSecondary = beam.iconSecondary,
        divider = beam.divider,
        primary = beam.primary,
        primaryCont = beam.primaryCont,
        onPrimaryCont = beam.onPrimaryCont,
        onPrimary = beam.onPrimary,
        outlineStrong = beam.outlineStrong,
        pro = beam.secondary,
        proCont = beam.secondaryCont,
        onPro = beam.onSecondaryCont,
        danger = beam.danger,
        dangerCont = beam.dangerCont
    )
}
