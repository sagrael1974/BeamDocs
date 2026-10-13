package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface

/**
 * One static placeholder block of a loading list: no shimmer, no text, no semantics. The folder hub
 * and the Start skeleton share it, so both loading surfaces read as one material.
 */
@Composable
internal fun ListSkeletonBlock(
    modifier: Modifier,
    radius: Dp = BeamRadius.sm
) {
    val palette = BeamColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(BeamSurface.groupInset.copy(alpha = if (palette.isDark) 0.48f else 0.82f))
    )
}
