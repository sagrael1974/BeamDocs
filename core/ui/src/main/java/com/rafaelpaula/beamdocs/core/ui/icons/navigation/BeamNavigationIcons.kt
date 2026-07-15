package com.rafaelpaula.beamdocs.core.ui.icons.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object BeamNavigationIcons {
    val Home = outlineIcon("BeamHome", strokeLineWidth = InactiveStroke, block = homePath)
    val HomeActive = outlineIcon("BeamHomeActive", strokeLineWidth = ActiveStroke, block = homePath)

    val Favorite = outlineIcon("BeamFavorite", strokeLineWidth = InactiveStroke, block = favoritePath)
    val FavoriteActive = outlineIcon("BeamFavoriteActive", strokeLineWidth = ActiveStroke, block = favoritePath)
    val FavoriteFilled = filledIcon("BeamFavoriteFilled", block = favoritePath)

    val Settings = settingsIcon("BeamSettings", outerStroke = 1.5f, innerStroke = InactiveStroke)
    val SettingsActive = settingsIcon("BeamSettingsActive", outerStroke = ActiveStroke, innerStroke = ActiveStroke)

    val Scan = ImageVector.Builder(
        name = "BeamScan",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = InactiveStroke, strokeLineCap = StrokeCap.Round) {
            moveTo(7f, 4f); horizontalLineTo(5f); curveTo(4.45f, 4f, 4f, 4.45f, 4f, 5f); verticalLineTo(7f)
            moveTo(17f, 4f); horizontalLineTo(19f); curveTo(19.55f, 4f, 20f, 4.45f, 20f, 5f); verticalLineTo(7f)
            moveTo(7f, 20f); horizontalLineTo(5f); curveTo(4.45f, 20f, 4f, 19.55f, 4f, 19f); verticalLineTo(17f)
            moveTo(17f, 20f); horizontalLineTo(19f); curveTo(19.55f, 20f, 20f, 19.55f, 20f, 19f); verticalLineTo(17f)
            moveTo(15.2f, 12f); curveTo(15.2f, 13.77f, 13.77f, 15.2f, 12f, 15.2f); curveTo(10.23f, 15.2f, 8.8f, 13.77f, 8.8f, 12f); curveTo(8.8f, 10.23f, 10.23f, 8.8f, 12f, 8.8f); curveTo(13.77f, 8.8f, 15.2f, 10.23f, 15.2f, 12f); close()
        }
    }.build()
}

private const val InactiveStroke = 1.8f
private const val ActiveStroke = 2.0f

private val homePath: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit = {
    moveTo(4f, 11.5f)
    lineTo(12f, 5f)
    lineTo(20f, 11.5f)
    verticalLineTo(20f)
    horizontalLineTo(15f)
    verticalLineTo(15f)
    horizontalLineTo(9f)
    verticalLineTo(20f)
    horizontalLineTo(4f)
    close()
}

private val favoritePath: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit = {
    moveTo(12f, 4.2f)
    lineTo(14.35f, 8.95f)
    lineTo(19.6f, 9.72f)
    lineTo(15.8f, 13.42f)
    lineTo(16.7f, 18.65f)
    lineTo(12f, 16.18f)
    lineTo(7.3f, 18.65f)
    lineTo(8.2f, 13.42f)
    lineTo(4.4f, 9.72f)
    lineTo(9.65f, 8.95f)
    close()
}

private fun settingsIcon(
    name: String,
    outerStroke: Float,
    innerStroke: Float
): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = innerStroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(15.5f, 12f)
            curveTo(15.5f, 13.93f, 13.93f, 15.5f, 12f, 15.5f)
            curveTo(10.07f, 15.5f, 8.5f, 13.93f, 8.5f, 12f)
            curveTo(8.5f, 10.07f, 10.07f, 8.5f, 12f, 8.5f)
            curveTo(13.93f, 8.5f, 15.5f, 10.07f, 15.5f, 12f)
            close()
        }
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = outerStroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(19f, 12f)
            curveTo(19f, 11.6f, 18.97f, 11.2f, 18.9f, 10.8f)
            lineTo(20.9f, 9.3f)
            lineTo(18.9f, 5.8f)
            lineTo(16.5f, 6.8f)
            curveTo(15.9f, 6.35f, 15.23f, 5.98f, 14.5f, 5.7f)
            lineTo(14.2f, 3f)
            horizontalLineTo(9.8f)
            lineTo(9.5f, 5.7f)
            curveTo(8.77f, 5.98f, 8.1f, 6.35f, 7.5f, 6.8f)
            lineTo(5.1f, 5.8f)
            lineTo(3.1f, 9.3f)
            lineTo(5.1f, 10.8f)
            curveTo(5.03f, 11.2f, 5f, 11.6f, 5f, 12f)
            curveTo(5f, 12.4f, 5.03f, 12.8f, 5.1f, 13.2f)
            lineTo(3.1f, 14.7f)
            lineTo(5.1f, 18.2f)
            lineTo(7.5f, 17.2f)
            curveTo(8.1f, 17.65f, 8.77f, 18.02f, 9.5f, 18.3f)
            lineTo(9.8f, 21f)
            horizontalLineTo(14.2f)
            lineTo(14.5f, 18.3f)
            curveTo(15.23f, 18.02f, 15.9f, 17.65f, 16.5f, 17.2f)
            lineTo(18.9f, 18.2f)
            lineTo(20.9f, 14.7f)
            lineTo(18.9f, 13.2f)
            curveTo(18.97f, 12.8f, 19f, 12.4f, 19f, 12f)
            close()
        }
    }.build()

private fun outlineIcon(
    name: String,
    strokeLineWidth: Float = InactiveStroke,
    block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeLineWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

private fun filledIcon(
    name: String,
    block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = SolidColor(Color.Black),
            stroke = null,
            pathBuilder = block
        )
    }.build()
