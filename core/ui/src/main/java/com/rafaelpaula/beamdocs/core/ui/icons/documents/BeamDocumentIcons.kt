package com.rafaelpaula.beamdocs.core.ui.icons.documents

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object BeamDocumentIcons {
    val Document = outlineIcon("BeamDocument", block = documentPath)

    /** The selected Dokumenty tab: the same outline as [Document] at the active stroke. */
    val DocumentActive = outlineIcon("BeamDocumentActive", ActiveStroke, documentPath)

    val PagesStack = outlineIcon("BeamPagesStack") {
        moveTo(8f, 5f); horizontalLineTo(16.5f); verticalLineTo(17.5f)
        moveTo(5.5f, 7.5f); horizontalLineTo(14f); verticalLineTo(20f); horizontalLineTo(5.5f); close()
        moveTo(7.5f, 11f); horizontalLineTo(12f)
        moveTo(7.5f, 14f); horizontalLineTo(12f)
        moveTo(7.5f, 17f); horizontalLineTo(10.5f)
    }

    val Search = outlineIcon("BeamSearch") {
        moveTo(10.5f, 5f); curveTo(13.54f, 5f, 16f, 7.46f, 16f, 10.5f); curveTo(16f, 13.54f, 13.54f, 16f, 10.5f, 16f); curveTo(7.46f, 16f, 5f, 13.54f, 5f, 10.5f); curveTo(5f, 7.46f, 7.46f, 5f, 10.5f, 5f); close()
        moveTo(14.5f, 14.5f); lineTo(20f, 20f)
    }

    val Reminder = outlineIcon("BeamReminder") {
        moveTo(6f, 8f); curveTo(6f, 4.7f, 8.7f, 2.5f, 12f, 2.5f); curveTo(15.3f, 2.5f, 18f, 4.7f, 18f, 8f); verticalLineTo(15.5f); lineTo(20f, 17.5f); horizontalLineTo(4f); lineTo(6f, 15.5f); close()
        moveTo(9.5f, 20f); curveTo(10f, 21f, 11f, 21.5f, 12f, 21.5f); curveTo(13f, 21.5f, 14f, 21f, 14.5f, 20f)
    }

    val DueDate = outlineIcon("BeamDueDate", block = dueDatePath)

    /** The selected Terminy tab: the same outline as [DueDate] at the active stroke. */
    val DueDateActive = outlineIcon("BeamDueDateActive", ActiveStroke, dueDatePath)

    val NotificationTime = outlineIcon("BeamNotificationTime") {
        moveTo(12f, 3.5f); curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f); curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f); curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f); curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f); close()
        moveTo(12f, 7f); verticalLineTo(12f); lineTo(15.5f, 14f)
    }
}

private const val InactiveStroke = 1.8f
private const val ActiveStroke = 2.0f

private val documentPath: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit = {
    moveTo(6f, 3.5f); horizontalLineTo(14f); lineTo(18f, 7.5f); verticalLineTo(20.5f); horizontalLineTo(6f); close()
    moveTo(14f, 3.5f); verticalLineTo(7.5f); horizontalLineTo(18f)
}

private val dueDatePath: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit = {
    moveTo(5f, 5.5f); horizontalLineTo(19f); verticalLineTo(19.5f); horizontalLineTo(5f); close()
    moveTo(8.5f, 3.5f); verticalLineTo(7.5f)
    moveTo(15.5f, 3.5f); verticalLineTo(7.5f)
    moveTo(5f, 9.5f); horizontalLineTo(19f)
}

private fun outlineIcon(
    name: String,
    stroke: Float = InactiveStroke,
    block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = stroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()
