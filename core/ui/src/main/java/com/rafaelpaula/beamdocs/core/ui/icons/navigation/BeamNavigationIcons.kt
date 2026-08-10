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

    val Settings = settingsIcon("BeamSettings", outerStroke = InactiveStroke, innerStroke = InactiveStroke)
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

// Optical grid: every navigation glyph is drawn so that its stroke-inclusive
// bounding box is ~17.2 tall and centred on y = 12. Without that the icons sit
// at visibly different heights in the bottom-nav row even though every Icon()
// gets the same dp size.
private val homePath: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit = {
    moveTo(4f, 11f)
    lineTo(12f, 4.3f)
    lineTo(20f, 11f)
    verticalLineTo(19.7f)
    horizontalLineTo(15f)
    verticalLineTo(14.6f)
    horizontalLineTo(9f)
    verticalLineTo(19.7f)
    horizontalLineTo(4f)
    close()
}

private val favoritePath: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit = {
    moveTo(12f, 4.4f)
    lineTo(14.36f, 9.55f)
    lineTo(19.99f, 10.2f)
    lineTo(15.82f, 14.04f)
    lineTo(16.94f, 19.6f)
    lineTo(12f, 16.82f)
    lineTo(7.06f, 19.6f)
    lineTo(8.18f, 14.04f)
    lineTo(4.01f, 10.2f)
    lineTo(9.64f, 9.55f)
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
            moveTo(15f, 12f)
            curveTo(15f, 13.66f, 13.66f, 15f, 12f, 15f)
            curveTo(10.34f, 15f, 9f, 13.66f, 9f, 12f)
            curveTo(9f, 10.34f, 10.34f, 9f, 12f, 9f)
            curveTo(13.66f, 9f, 15f, 10.34f, 15f, 12f)
            close()
        }
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = outerStroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(18f, 12f)
            curveTo(18f, 11.66f, 17.96f, 11.32f, 17.91f, 10.97f)
            lineTo(19.61f, 9.69f)
            lineTo(17.91f, 6.7f)
            lineTo(15.85f, 7.55f)
            curveTo(15.34f, 7.17f, 14.76f, 6.85f, 14.14f, 6.61f)
            lineTo(13.88f, 4.3f)
            horizontalLineTo(10.12f)
            lineTo(9.86f, 6.61f)
            curveTo(9.24f, 6.85f, 8.66f, 7.17f, 8.15f, 7.55f)
            lineTo(6.1f, 6.7f)
            lineTo(4.39f, 9.69f)
            lineTo(6.1f, 10.97f)
            curveTo(6.04f, 11.32f, 6.01f, 11.66f, 6.01f, 12f)
            curveTo(6.01f, 12.34f, 6.04f, 12.68f, 6.1f, 13.03f)
            lineTo(4.39f, 14.31f)
            lineTo(6.1f, 17.3f)
            lineTo(8.15f, 16.45f)
            curveTo(8.66f, 16.83f, 9.24f, 17.15f, 9.86f, 17.39f)
            lineTo(10.12f, 19.7f)
            horizontalLineTo(13.88f)
            lineTo(14.14f, 17.39f)
            curveTo(14.76f, 17.15f, 15.34f, 16.83f, 15.85f, 16.45f)
            lineTo(17.91f, 17.3f)
            lineTo(19.61f, 14.31f)
            lineTo(17.91f, 13.03f)
            curveTo(17.96f, 12.68f, 18f, 12.34f, 18f, 12f)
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
