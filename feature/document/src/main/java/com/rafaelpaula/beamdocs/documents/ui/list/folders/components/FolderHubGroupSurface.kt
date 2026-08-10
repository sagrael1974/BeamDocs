package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** Where a folder row sits inside its visual group, so the group reads as one surface. */
internal enum class FolderGroupPosition {
    SINGLE,
    FIRST,
    MIDDLE,
    LAST
}

internal fun folderGroupPositionFor(index: Int, count: Int): FolderGroupPosition = when {
    count <= 1 -> FolderGroupPosition.SINGLE
    index == 0 -> FolderGroupPosition.FIRST
    index == count - 1 -> FolderGroupPosition.LAST
    else -> FolderGroupPosition.MIDDLE
}

private val FolderGroupPosition.hasTopEdge: Boolean
    get() = this == FolderGroupPosition.FIRST || this == FolderGroupPosition.SINGLE

private val FolderGroupPosition.hasBottomEdge: Boolean
    get() = this == FolderGroupPosition.LAST || this == FolderGroupPosition.SINGLE

private fun folderGroupShape(position: FolderGroupPosition, radius: Dp): Shape {
    val top = if (position.hasTopEdge) radius else 0.dp
    val bottom = if (position.hasBottomEdge) radius else 0.dp
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom
    )
}

/**
 * Draws the grouped-row surface for a single folder row. The group cannot be one
 * `Surface { Column { ... } }` because every folder row must stay its own `LazyColumn`
 * item (see `folderRootListIndexForFolder`), so each row paints its own slice of the
 * group and the rounded corners come from its [position].
 *
 * The clip is mandatory: the row's pressed/selected state layer uses `RectangleShape`
 * and would otherwise bleed past the rounded first/last corners.
 */
@Composable
internal fun Modifier.folderGroupSurface(position: FolderGroupPosition): Modifier {
    val palette = BeamColors.current
    val radius = BeamRadius.lg
    val shape = remember(position, radius) { folderGroupShape(position, radius) }
    val borderColor = palette.borderSoft
    val strokeWidth = BeamUi.borderHairline
    // Light mode needs the hairline outline to separate the group from the background;
    // in dark mode surfaceLow already carries enough tonal contrast.
    val drawOutline = !palette.isDark
    return this
        .clip(shape)
        .background(palette.surfaceLow)
        .then(
            if (!drawOutline) {
                Modifier
            } else {
                Modifier.drawBehind {
                    val stroke = strokeWidth.toPx()
                    val radiusPx = radius.toPx()
                    // Non-terminal edges are pushed outside the bounds so the clip above
                    // removes them: only the side hairlines survive on middle rows.
                    val top = if (position.hasTopEdge) stroke / 2f else -radiusPx
                    val bottom = if (position.hasBottomEdge) {
                        size.height - stroke / 2f
                    } else {
                        size.height + radiusPx
                    }
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(stroke / 2f, top),
                        size = Size(size.width - stroke, bottom - top),
                        cornerRadius = CornerRadius(radiusPx),
                        style = Stroke(width = stroke)
                    )
                }
            }
        )
}
