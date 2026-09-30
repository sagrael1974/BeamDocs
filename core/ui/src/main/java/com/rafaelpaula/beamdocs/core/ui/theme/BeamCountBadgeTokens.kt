package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The count badge grows around this text and padding at every font scale. */
object BeamCountBadgeTokens {
    val minimumHeight = 28.dp
    val label = AppTypography.labelMedium.copy(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    )
}
