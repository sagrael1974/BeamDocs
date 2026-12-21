package com.rafaelpaula.beamdocs.core.ui.icons.storage

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Storage and privacy geometry. Components own status, tint and motion. */
internal object BeamStorageIcons {
    val Backup = archiveIcon("BeamBackup") {
        moveTo(12f, 17.5f); verticalLineTo(10f)
        moveTo(8.5f, 13.5f); lineTo(12f, 10f); lineTo(15.5f, 13.5f)
    }

    val Restore = archiveIcon("BeamRestore") {
        moveTo(12f, 10f); verticalLineTo(17.5f)
        moveTo(8.5f, 14f); lineTo(12f, 17.5f); lineTo(15.5f, 14f)
    }

    val Archive = archiveIcon("BeamArchive")

    val Lock = lockIcon("BeamLock", unlocked = false)
    val Unlock = lockIcon("BeamUnlock", unlocked = true)

    /** Offers to show a hidden password: an open eye. */
    val PasswordShow = eyeIcon("BeamPasswordShow", crossed = false)

    /** Offers to hide a shown password: the eye struck through. */
    val PasswordHide = eyeIcon("BeamPasswordHide", crossed = true)
}

private fun eyeIcon(name: String, crossed: Boolean): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(2.5f, 12f); curveTo(4.6f, 7.9f, 8f, 5.75f, 12f, 5.75f)
            curveTo(16f, 5.75f, 19.4f, 7.9f, 21.5f, 12f)
            curveTo(19.4f, 16.1f, 16f, 18.25f, 12f, 18.25f)
            curveTo(8f, 18.25f, 4.6f, 16.1f, 2.5f, 12f); close()
            moveTo(15f, 12f); curveTo(15f, 13.66f, 13.66f, 15f, 12f, 15f)
            curveTo(10.34f, 15f, 9f, 13.66f, 9f, 12f)
            curveTo(9f, 10.34f, 10.34f, 9f, 12f, 9f)
            curveTo(13.66f, 9f, 15f, 10.34f, 15f, 12f); close()
            if (crossed) {
                moveTo(4f, 4f); lineTo(20f, 20f)
            }
        }
    }.build()

private fun archiveIcon(name: String, addition: PathBuilder.() -> Unit = {}): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4f, 5.5f); horizontalLineTo(20f); verticalLineTo(8.5f); horizontalLineTo(4f); close()
            moveTo(5.5f, 8.5f); verticalLineTo(19.5f); horizontalLineTo(18.5f); verticalLineTo(8.5f)
            addition()
        }
    }.build()

private fun lockIcon(name: String, unlocked: Boolean): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(5.5f, 10f); horizontalLineTo(18.5f); verticalLineTo(20f); horizontalLineTo(5.5f); close()
            if (unlocked) {
                moveTo(8.5f, 10f); verticalLineTo(7.5f); curveTo(8.5f, 4.75f, 10.74f, 3f, 13.5f, 3f)
                curveTo(15.3f, 3f, 16.9f, 4.05f, 17.65f, 5.65f)
            } else {
                moveTo(8.5f, 10f); verticalLineTo(7.5f); curveTo(8.5f, 5.01f, 10.51f, 3f, 13f, 3f)
                curveTo(15.49f, 3f, 17.5f, 5.01f, 17.5f, 7.5f); verticalLineTo(10f)
            }
            moveTo(12f, 14f); verticalLineTo(16.25f)
        }
    }.build()
