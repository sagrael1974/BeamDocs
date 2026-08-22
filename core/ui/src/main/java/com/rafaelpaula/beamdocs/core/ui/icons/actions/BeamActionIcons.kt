package com.rafaelpaula.beamdocs.core.ui.icons.actions

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object BeamActionIcons {
    val MoreVertical = dotsIcon("BeamMoreVertical", vertical = true)
    val MoreHorizontal = dotsIcon("BeamMoreHorizontal", vertical = false)

    val Add = technicalIcon("BeamAdd") {
        moveTo(12f, 5f)
        verticalLineTo(19f)
        moveTo(5f, 12f)
        horizontalLineTo(19f)
    }

    // Same bar geometry and stroke as [Add], so a −/+ pair sits on one optical
    // baseline. Typographic "−"/"+" glyphs do not.
    val Minus = technicalIcon("BeamMinus") {
        moveTo(5f, 12f)
        horizontalLineTo(19f)
    }

    val External = technicalIcon("BeamExternal", autoMirror = true) {
        moveTo(14f, 5f)
        horizontalLineTo(19f)
        verticalLineTo(10f)
        moveTo(19f, 5f)
        lineTo(11.5f, 12.5f)
        moveTo(10f, 7f)
        horizontalLineTo(6f)
        curveTo(5.45f, 7f, 5f, 7.45f, 5f, 8f)
        verticalLineTo(18f)
        curveTo(5f, 18.55f, 5.45f, 19f, 6f, 19f)
        horizontalLineTo(16f)
        curveTo(16.55f, 19f, 17f, 18.55f, 17f, 18f)
        verticalLineTo(14f)
    }

    val Back = technicalIcon("BeamBack", autoMirror = true) {
        moveTo(19f, 12f)
        horizontalLineTo(5f)
        moveTo(11f, 6f)
        lineTo(5f, 12f)
        lineTo(11f, 18f)
    }

    val Forward = technicalIcon("BeamForward", autoMirror = true) {
        moveTo(5f, 12f)
        horizontalLineTo(19f)
        moveTo(13f, 6f)
        lineTo(19f, 12f)
        lineTo(13f, 18f)
    }

    val ChevronLeft = technicalIcon("BeamChevronLeft", autoMirror = true) {
        moveTo(14.5f, 6f)
        lineTo(8.5f, 12f)
        lineTo(14.5f, 18f)
    }

    val ChevronRight = technicalIcon("BeamChevronRight", autoMirror = true) {
        moveTo(9.5f, 6f)
        lineTo(15.5f, 12f)
        lineTo(9.5f, 18f)
    }

    val ChevronUp = technicalIcon("BeamChevronUp") {
        moveTo(6f, 14.5f)
        lineTo(12f, 8.5f)
        lineTo(18f, 14.5f)
    }

    val ChevronDown = technicalIcon("BeamChevronDown") {
        moveTo(6f, 9.5f)
        lineTo(12f, 15.5f)
        lineTo(18f, 9.5f)
    }

    val Close = technicalIcon("BeamClose") {
        moveTo(6.5f, 6.5f)
        lineTo(17.5f, 17.5f)
        moveTo(17.5f, 6.5f)
        lineTo(6.5f, 17.5f)
    }

    val Copy = technicalIcon("BeamCopy") {
        moveTo(9.5f, 4.5f)
        horizontalLineTo(18.5f)
        curveTo(19.05f, 4.5f, 19.5f, 4.95f, 19.5f, 5.5f)
        verticalLineTo(14.5f)
        curveTo(19.5f, 15.05f, 19.05f, 15.5f, 18.5f, 15.5f)
        horizontalLineTo(9.5f)
        curveTo(8.95f, 15.5f, 8.5f, 15.05f, 8.5f, 14.5f)
        verticalLineTo(5.5f)
        curveTo(8.5f, 4.95f, 8.95f, 4.5f, 9.5f, 4.5f)
        close()
        moveTo(5.5f, 8.5f)
        horizontalLineTo(4.5f)
        verticalLineTo(18.5f)
        curveTo(4.5f, 19.05f, 4.95f, 19.5f, 5.5f, 19.5f)
        horizontalLineTo(15.5f)
        verticalLineTo(18.5f)
    }

    val Check = technicalIcon("BeamCheck") {
        moveTo(5.5f, 12.5f)
        lineTo(10f, 17f)
        lineTo(18.5f, 7f)
    }

    val Sparkle = technicalIcon("BeamSparkle") {
        moveTo(12f, 3.5f)
        lineTo(13.4f, 8.6f)
        lineTo(18.5f, 10f)
        lineTo(13.4f, 11.4f)
        lineTo(12f, 16.5f)
        lineTo(10.6f, 11.4f)
        lineTo(5.5f, 10f)
        lineTo(10.6f, 8.6f)
        close()
        moveTo(18f, 15.5f)
        lineTo(18.6f, 17.4f)
        lineTo(20.5f, 18f)
        lineTo(18.6f, 18.6f)
        lineTo(18f, 20.5f)
        lineTo(17.4f, 18.6f)
        lineTo(15.5f, 18f)
        lineTo(17.4f, 17.4f)
        close()
    }

    val Theme = technicalIcon("BeamTheme") {
        moveTo(12f, 4f)
        curveTo(16.42f, 4f, 20f, 7.58f, 20f, 12f)
        curveTo(20f, 16.42f, 16.42f, 20f, 12f, 20f)
        curveTo(7.58f, 20f, 4f, 16.42f, 4f, 12f)
        curveTo(4f, 7.58f, 7.58f, 4f, 12f, 4f)
        close()
        moveTo(12f, 4f)
        verticalLineTo(20f)
        curveTo(14.2f, 20f, 16f, 16.42f, 16f, 12f)
        curveTo(16f, 7.58f, 14.2f, 4f, 12f, 4f)
    }

    val Language = technicalIcon("BeamLanguage") {
        moveTo(4f, 7f)
        horizontalLineTo(14f)
        moveTo(9f, 4.5f)
        verticalLineTo(7f)
        moveTo(6f, 7f)
        curveTo(6.8f, 10.2f, 9.2f, 12.7f, 13f, 14f)
        moveTo(12f, 7f)
        curveTo(11.4f, 10.4f, 9.2f, 13.1f, 5f, 15f)
        moveTo(14.5f, 19.5f)
        lineTo(17f, 13f)
        lineTo(19.5f, 19.5f)
        moveTo(15.4f, 17.2f)
        horizontalLineTo(18.6f)
    }

    val Bug = technicalIcon("BeamBug") {
        moveTo(8f, 9f)
        curveTo(8f, 6.8f, 9.8f, 5f, 12f, 5f)
        curveTo(14.2f, 5f, 16f, 6.8f, 16f, 9f)
        verticalLineTo(15f)
        curveTo(16f, 17.2f, 14.2f, 19f, 12f, 19f)
        curveTo(9.8f, 19f, 8f, 17.2f, 8f, 15f)
        close()
        moveTo(9f, 5.5f)
        lineTo(7f, 3.5f)
        moveTo(15f, 5.5f)
        lineTo(17f, 3.5f)
        moveTo(8f, 11f)
        horizontalLineTo(5f)
        moveTo(16f, 11f)
        horizontalLineTo(19f)
        moveTo(8f, 15f)
        horizontalLineTo(5f)
        moveTo(16f, 15f)
        horizontalLineTo(19f)
        moveTo(12f, 9f)
        verticalLineTo(19f)
    }

    val Info = technicalIcon("BeamInfo") {
        moveTo(21f, 12f)
        curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
        curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
        curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
        curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
        moveTo(12f, 10.5f)
        verticalLineTo(16.5f)
        moveTo(12f, 7.5f)
        verticalLineTo(7.6f)
    }

    val Policy = technicalIcon("BeamPolicy") {
        moveTo(12f, 3.5f)
        lineTo(18.5f, 6f)
        verticalLineTo(11f)
        curveTo(18.5f, 15.2f, 16f, 18.4f, 12f, 20.5f)
        curveTo(8f, 18.4f, 5.5f, 15.2f, 5.5f, 11f)
        verticalLineTo(6f)
        close()
        moveTo(9f, 12f)
        lineTo(11f, 14f)
        lineTo(15.5f, 9.5f)
    }

    val Filter = technicalIcon("BeamFilter") {
        moveTo(4.5f, 6f)
        horizontalLineTo(19.5f)
        moveTo(7.5f, 12f)
        horizontalLineTo(16.5f)
        moveTo(10.5f, 18f)
        horizontalLineTo(13.5f)
    }

    val Tune = technicalIcon("BeamTune") {
        moveTo(4.5f, 7f)
        horizontalLineTo(9.2f)
        moveTo(14.8f, 7f)
        horizontalLineTo(19.5f)
        moveTo(12f, 4.6f)
        curveTo(13.33f, 4.6f, 14.4f, 5.67f, 14.4f, 7f)
        curveTo(14.4f, 8.33f, 13.33f, 9.4f, 12f, 9.4f)
        curveTo(10.67f, 9.4f, 9.6f, 8.33f, 9.6f, 7f)
        curveTo(9.6f, 5.67f, 10.67f, 4.6f, 12f, 4.6f)
        close()
        moveTo(4.5f, 17f)
        horizontalLineTo(9.2f)
        moveTo(14.8f, 17f)
        horizontalLineTo(19.5f)
        moveTo(12f, 14.6f)
        curveTo(13.33f, 14.6f, 14.4f, 15.67f, 14.4f, 17f)
        curveTo(14.4f, 18.33f, 13.33f, 19.4f, 12f, 19.4f)
        curveTo(10.67f, 19.4f, 9.6f, 18.33f, 9.6f, 17f)
        curveTo(9.6f, 15.67f, 10.67f, 14.6f, 12f, 14.6f)
        close()
    }

    val Sort = technicalIcon("BeamSort") {
        moveTo(7f, 5f)
        verticalLineTo(19f)
        moveTo(4.5f, 7.5f)
        lineTo(7f, 5f)
        lineTo(9.5f, 7.5f)
        moveTo(17f, 19f)
        verticalLineTo(5f)
        moveTo(14.5f, 16.5f)
        lineTo(17f, 19f)
        lineTo(19.5f, 16.5f)
    }

    val Reorder = technicalIcon("BeamReorder") {
        moveTo(8f, 7f)
        horizontalLineTo(18.5f)
        moveTo(8f, 12f)
        horizontalLineTo(18.5f)
        moveTo(8f, 17f)
        horizontalLineTo(18.5f)
        moveTo(5f, 7f)
        verticalLineTo(7.1f)
        moveTo(5f, 12f)
        verticalLineTo(12.1f)
        moveTo(5f, 17f)
        verticalLineTo(17.1f)
    }

    val Selection = technicalIcon("BeamSelection") {
        moveTo(9.5f, 4.5f)
        horizontalLineTo(18.5f)
        curveTo(19.05f, 4.5f, 19.5f, 4.95f, 19.5f, 5.5f)
        verticalLineTo(14.5f)
        curveTo(19.5f, 15.05f, 19.05f, 15.5f, 18.5f, 15.5f)
        horizontalLineTo(9.5f)
        curveTo(8.95f, 15.5f, 8.5f, 15.05f, 8.5f, 14.5f)
        verticalLineTo(5.5f)
        curveTo(8.5f, 4.95f, 8.95f, 4.5f, 9.5f, 4.5f)
        close()
        moveTo(4.5f, 8.5f)
        verticalLineTo(18.5f)
        curveTo(4.5f, 19.05f, 4.95f, 19.5f, 5.5f, 19.5f)
        horizontalLineTo(15.5f)
    }
}

private fun dotsIcon(name: String, vertical: Boolean): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = SolidColor(Color.Black)) {
        val points = if (vertical) listOf(12f to 5f, 12f to 12f, 12f to 19f) else listOf(5f to 12f, 12f to 12f, 19f to 12f)
        points.forEach { (x, y) ->
            moveTo(x + 1.5f, y)
            curveTo(x + 1.5f, y + .83f, x + .83f, y + 1.5f, x, y + 1.5f)
            curveTo(x - .83f, y + 1.5f, x - 1.5f, y + .83f, x - 1.5f, y)
            curveTo(x - 1.5f, y - .83f, x - .83f, y - 1.5f, x, y - 1.5f)
            curveTo(x + .83f, y - 1.5f, x + 1.5f, y - .83f, x + 1.5f, y)
            close()
        }
    }
}.build()

private fun technicalIcon(
    name: String,
    autoMirror: Boolean = false,
    block: PathBuilder.() -> Unit
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror
).apply {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block
    )
}.build()
