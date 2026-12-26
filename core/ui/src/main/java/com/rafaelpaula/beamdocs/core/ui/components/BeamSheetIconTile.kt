package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSheetTokens

/**
 * The square with an icon that starts a sheet's row or tile (boards B-Przenies and B-Przypomnienie).
 * Decorative: the row names what it does. A folder has its own square, [BeamFolderTile].
 */
@Composable
fun BeamSheetIconTile(icon: ImageVector, container: Color, content: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(BeamSheetTokens.iconTile)
            .background(container, RoundedCornerShape(BeamSheetTokens.iconTileRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(BeamSheetTokens.iconTileIcon),
            tint = content
        )
    }
}
