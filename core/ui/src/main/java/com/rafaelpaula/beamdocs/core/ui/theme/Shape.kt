package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes

val BeamShapes = Shapes(
    extraSmall = RoundedCornerShape(BeamRadius.xs),
    small = RoundedCornerShape(BeamRadius.sm),
    medium = RoundedCornerShape(BeamRadius.md),
    large = RoundedCornerShape(BeamRadius.lg),
    extraLarge = RoundedCornerShape(BeamRadius.xl)
)
