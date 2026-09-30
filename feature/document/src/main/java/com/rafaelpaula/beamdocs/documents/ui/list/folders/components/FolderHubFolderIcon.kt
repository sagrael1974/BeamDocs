package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Folder icon tile. Populated and empty folders render identically: folders carry no
 * Smart/PRO color identity, and the empty state is communicated by the row meta text
 * ("Pusty") rather than by a dimmed icon that would drop below the 3:1 non-text
 * contrast minimum.
 */
@Composable
internal fun FolderHubFolderIcon(
    isSystemFolder: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier.size(BeamUi.folderRowIconContainer),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = BeamSurface.groupInset,
        contentColor = palette.iconSecondary
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // The same folder symbol as the Foldery tab and the document cards; only
            // Unsortiert, which is not a folder, takes the archive box.
            Icon(
                imageVector = if (isSystemFolder) BeamIcons.Archive else BeamIcons.Folder,
                contentDescription = null,
                tint = palette.iconSecondary,
                modifier = Modifier.size(BeamUi.iconLg)
            )
        }
    }
}

@Composable
internal fun FolderPinnedIndicator(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current

    Surface(
        modifier = modifier
            .width(26.dp)
            .height(22.dp),
        shape = RoundedCornerShape(BeamRadius.pill),
        color = palette.surfaceMuted,
        contentColor = palette.iconSecondary,
        border = BorderStroke(
            width = BeamUi.borderHairline,
            color = BeamSurface.borderSubtle
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = BeamIcons.Pin,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
        }
    }
}
