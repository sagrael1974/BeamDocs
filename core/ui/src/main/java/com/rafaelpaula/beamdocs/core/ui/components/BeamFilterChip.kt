package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BeamFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val backgroundColor = if (selected) stateLayer.selectedContainer else BeamSurface.surfaceRaised
    val textColor = if (selected) palette.primary else palette.textPrimary
    val borderColor = if (selected) stateLayer.selectedBorder else palette.borderSoft

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = BeamUi.minTouchTarget)
            .clickable { onClick() },
        shape = RoundedCornerShape(BeamRadius.sm),
        color = backgroundColor,
        contentColor = textColor,
        border = BorderStroke(BeamUi.borderThin, borderColor)
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space16),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = BeamType.chipLabel,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
