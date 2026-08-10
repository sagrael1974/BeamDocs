package com.rafaelpaula.beamdocs.core.ui.icons.organization

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object BeamOrganizationIcons {
    val Folder = folderIcon("BeamFolder") {}

    /** A selected folder has a distinct tab path, not merely a different tint. */
    val FolderSelected = folderIcon("BeamFolderSelected") {
        moveTo(4f, 6.5f)
        horizontalLineTo(20f)
    }
    val FolderSelectedActive = folderIcon("BeamFolderSelectedActive", strokeLineWidth = ActiveStroke) {
        moveTo(4f, 6.5f)
        horizontalLineTo(20f)
    }

    val FolderPlus = folderIcon("BeamFolderPlus") {
        moveTo(16.5f, 14f)
        horizontalLineTo(21f)
        moveTo(18.75f, 11.75f)
        verticalLineTo(16.25f)
    }

    val Pin = pinIcon("BeamPin")
}

private fun pinIcon(
    name: String,
    strokeLineWidth: Float = InactiveStroke
): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = strokeLineWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ) {
        moveTo(14.5f, 4.5f)
        lineTo(19.5f, 9.5f)
        moveTo(16.8f, 6.8f)
        lineTo(12.6f, 11f)
        curveTo(12.2f, 11.4f, 12.05f, 12f, 12.25f, 12.55f)
        lineTo(12.75f, 14f)
        lineTo(10f, 16.75f)
        lineTo(7.25f, 14f)
        lineTo(10f, 11.25f)
        lineTo(11.45f, 11.75f)
        curveTo(12f, 11.95f, 12.6f, 11.8f, 13f, 11.4f)
        lineTo(17.2f, 7.2f)
        moveTo(10f, 16.75f)
        lineTo(5.5f, 21.25f)
    }
}.build()

private fun folderIcon(
    name: String,
    strokeLineWidth: Float = InactiveStroke,
    addition: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = strokeLineWidth, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
        // Centred on the 24x24 grid (stroke-inclusive box y 4.1..19.9). The
        // glyph used to sit 2 units low, which read as a misaligned bottom-nav
        // icon next to the home/star/settings glyphs.
        moveTo(3.5f, 5f)
        horizontalLineTo(9.5f)
        lineTo(11.5f, 7f)
        horizontalLineTo(20.5f)
        verticalLineTo(17f)
        curveTo(20.5f, 18.1f, 19.6f, 19f, 18.5f, 19f)
        horizontalLineTo(5.5f)
        curveTo(4.4f, 19f, 3.5f, 18.1f, 3.5f, 17f)
        close()
    }
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = strokeLineWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = addition
    )
}.build()

private const val InactiveStroke = 1.8f
private const val ActiveStroke = 2.0f
