package com.rafaelpaula.beamdocs.core.ui.icons.actions

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object BeamActionIcons {
    val MoreVertical = dotsIcon("BeamMoreVertical", vertical = true)
    val MoreHorizontal = dotsIcon("BeamMoreHorizontal", vertical = false)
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
