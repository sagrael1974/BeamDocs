package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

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
    val dangerCont: Color
)

@Composable
internal fun settingsPalette(): SettingsPalette {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        SettingsPalette(
            bg = Color(0xFF0B1117),
            surface = Color(0xFF161B22),
            surfaceVar = Color(0xFF21262D),
            borderSoft = Color(0xFF262C34),
            text = Color(0xFFF0F6FC),
            textSub = Color(0xFFC9D1D9),
            textMuted = Color(0xFF8B949E),
            textTertiary = Color(0xFF6E7681),
            primary = Color(0xFF2DD4BF),
            onPrimary = Color(0xFF002020),
            pro = Color(0xFF7B8FFF),
            proCont = Color(0xFF7B8FFF).copy(alpha = 0.18f),
            onPro = Color(0xFF0B1117),
            danger = Color(0xFFF87171),
            dangerCont = Color(0xFFF87171).copy(alpha = 0.16f)
        )
    } else {
        SettingsPalette(
            bg = Color(0xFFF6F8FA),
            surface = Color(0xFFFFFFFF),
            surfaceVar = Color(0xFFEEF2F4),
            borderSoft = Color(0xFFE5EAF0),
            text = Color(0xFF102027),
            textSub = Color(0xFF3D4A57),
            textMuted = Color(0xFF5F6B78),
            textTertiary = Color(0xFF7E8A96),
            primary = Color(0xFF006D68),
            onPrimary = Color(0xFFFFFFFF),
            pro = Color(0xFF4F6BFF),
            proCont = Color(0xFFE0E5FF),
            onPro = Color(0xFFFFFFFF),
            danger = Color(0xFFD92D20),
            dangerCont = Color(0xFFFBE5E2)
        )
    }
}
