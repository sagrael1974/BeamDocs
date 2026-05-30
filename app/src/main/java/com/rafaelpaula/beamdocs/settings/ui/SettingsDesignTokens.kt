package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors

@Immutable
internal data class SettingsPalette(
    val bg: Color,
    val surface: Color,
    val surfaceVar: Color,
    val borderSoft: Color,
    val text: Color,
    val textSub: Color,
    val textMuted: Color,
    val textTertiary: Color,
    val primary: Color,
    val onPrimary: Color,
    val pro: Color,
    val proCont: Color,
    val onPro: Color,
    val danger: Color,
    val dangerCont: Color,
    val proBorder: Color
)

@Composable
internal fun settingsPalette(): SettingsPalette {
    val beam = BeamColors.current
    return SettingsPalette(
        bg = beam.bg,
        surface = beam.surface,
        surfaceVar = beam.surfaceVar,
        borderSoft = beam.borderSoft,
        text = beam.text,
        textSub = beam.textSub,
        textMuted = beam.textMuted,
        textTertiary = beam.textTertiary,
        primary = beam.primary,
        onPrimary = beam.onPrimary,
        pro = beam.premium,
        proCont = beam.premiumCont,
        onPro = beam.onPremium,
        danger = beam.danger,
        dangerCont = beam.dangerCont,
        proBorder = beam.premiumBorder
    )
}
