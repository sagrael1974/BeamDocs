package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
        color = palette.surfaceMuted,
        contentColor = palette.iconSecondary,
        border = if (isSystemFolder) {
            null
        } else {
            BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
        }
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (isSystemFolder) {
                Icon(
                    imageVector = BeamIcons.Archive,
                    contentDescription = null,
                    tint = palette.iconSecondary,
                    modifier = Modifier.size(BeamUi.iconLg)
                )
            } else {
                FolderArchiveIndexGlyph(
                    modifier = Modifier.size(BeamUi.iconLg)
                )
            }
        }
    }
}

@Composable
private fun FolderArchiveIndexGlyph(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val strokeColor = palette.iconSecondary
    val detailColor = palette.iconSecondary.copy(alpha = 0.46f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = (w * 0.075f).coerceAtLeast(1.5f)
        val folderPath = Path().apply {
            moveTo(w * 0.16f, h * 0.34f)
            lineTo(w * 0.38f, h * 0.34f)
            lineTo(w * 0.46f, h * 0.24f)
            lineTo(w * 0.78f, h * 0.24f)
            quadraticBezierTo(w * 0.86f, h * 0.24f, w * 0.86f, h * 0.32f)
            lineTo(w * 0.86f, h * 0.76f)
            quadraticBezierTo(w * 0.86f, h * 0.84f, w * 0.78f, h * 0.84f)
            lineTo(w * 0.22f, h * 0.84f)
            quadraticBezierTo(w * 0.14f, h * 0.84f, w * 0.14f, h * 0.76f)
            lineTo(w * 0.14f, h * 0.42f)
            quadraticBezierTo(w * 0.14f, h * 0.34f, w * 0.16f, h * 0.34f)
            close()
        }
        drawPath(
            path = folderPath,
            color = strokeColor,
            style = Stroke(width = strokeWidth)
        )
        drawLine(
            color = detailColor,
            start = Offset(w * 0.26f, h * 0.56f),
            end = Offset(w * 0.56f, h * 0.56f),
            strokeWidth = strokeWidth * 0.72f
        )
        drawLine(
            color = detailColor,
            start = Offset(w * 0.26f, h * 0.68f),
            end = Offset(w * 0.48f, h * 0.68f),
            strokeWidth = strokeWidth * 0.72f
        )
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
