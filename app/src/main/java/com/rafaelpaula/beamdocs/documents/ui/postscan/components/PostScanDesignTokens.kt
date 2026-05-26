package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Immutable
internal data class PostScanPalette(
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
    val primaryCont: Color,
    val onPrimaryCont: Color,
    val success: Color,
    val successCont: Color,
    val danger: Color,
    val dangerCont: Color
)

@Composable
internal fun postScanPalette(): PostScanPalette {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        PostScanPalette(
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
            primaryCont = Color(0xFF2DD4BF).copy(alpha = 0.18f),
            onPrimaryCont = Color(0xFFCCE8E7),
            success = Color(0xFF3FBA77),
            successCont = Color(0xFF3FBA77).copy(alpha = 0.18f),
            danger = Color(0xFFF87171),
            dangerCont = Color(0xFFF87171).copy(alpha = 0.16f)
        )
    } else {
        PostScanPalette(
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
            primaryCont = Color(0xFFCCE8E7),
            onPrimaryCont = Color(0xFF003E3B),
            success = Color(0xFF1F8A5B),
            successCont = Color(0xFFD5EBDD),
            danger = Color(0xFFD92D20),
            dangerCont = Color(0xFFFBE5E2)
        )
    }
}
