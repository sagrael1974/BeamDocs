package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The decorative icon that heads an empty document surface - Start, Ulubione and an empty folder -
 * so the three read as one family. The message below it carries the meaning.
 */
@Composable
internal fun EmptyStateMotif(
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(BeamRadius.pill),
        color = BeamColors.current.surfaceMuted,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(BeamUi.borderHairline, BeamColors.current.borderSoft)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier
                .padding(BeamUi.space16)
                .size(BeamUi.iconLg)
        )
    }
}
