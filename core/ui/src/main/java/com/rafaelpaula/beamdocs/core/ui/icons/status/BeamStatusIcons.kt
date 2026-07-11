package com.rafaelpaula.beamdocs.core.ui.icons.status

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Global status geometry. Components own color, surface, size and motion. */
internal object BeamStatusIcons {
    val Warning = statusIcon("BeamWarning") {
        moveTo(12f, 4f)
        lineTo(21f, 19.5f)
        horizontalLineTo(3f)
        close()
        moveTo(12f, 9f)
        verticalLineTo(13.5f)
        moveTo(12f, 16.5f)
        verticalLineTo(16.6f)
    }

    val Error = statusIcon("BeamError") {
        moveTo(21f, 12f)
        curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
        curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
        curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
        curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
        moveTo(8.8f, 8.8f)
        lineTo(15.2f, 15.2f)
        moveTo(15.2f, 8.8f)
        lineTo(8.8f, 15.2f)
    }

    val Success = statusIcon("BeamSuccess") {
        moveTo(21f, 12f)
        curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
        curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
        curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
        curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
        moveTo(7.8f, 12.2f)
        lineTo(10.8f, 15.2f)
        lineTo(16.5f, 9.5f)
    }

    val Processing = statusIcon("BeamProcessing") {
        moveTo(19.5f, 8f)
        curveTo(18.1f, 5.6f, 15.5f, 4f, 12.5f, 4f)
        curveTo(8.1f, 4f, 4.5f, 7.6f, 4.5f, 12f)
        moveTo(16.8f, 8f)
        horizontalLineTo(19.5f)
        verticalLineTo(5.3f)
        moveTo(4.5f, 16f)
        curveTo(5.9f, 18.4f, 8.5f, 20f, 11.5f, 20f)
        curveTo(15.9f, 20f, 19.5f, 16.4f, 19.5f, 12f)
        moveTo(7.2f, 16f)
        horizontalLineTo(4.5f)
        verticalLineTo(18.7f)
    }
}

private fun statusIcon(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()
