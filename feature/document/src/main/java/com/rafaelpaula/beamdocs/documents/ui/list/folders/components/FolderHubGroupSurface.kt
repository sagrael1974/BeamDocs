package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface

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
 * The fill and the outline are `BeamSurface`'s group roles, shared with the Settings
 * sections. Each slice draws its part of the one outline: both sides, plus the top on
 * the first row and the bottom on the last, so a group never shows a line between rows.
 * The outline sits behind the row content, where the selected and focused borders the
 * row draws itself stay on top of it.
 *
 * The clip is mandatory: the row's pressed/selected state layer uses `RectangleShape`
 * and would otherwise bleed past the rounded first/last corners.
 */
@Composable
internal fun Modifier.folderGroupSurface(position: FolderGroupPosition): Modifier {
    val radius = BeamRadius.lg
    val shape = remember(position, radius) { folderGroupShape(position, radius) }
    val border = BeamSurface.groupBorder
    return this
        .clip(shape)
        .background(BeamSurface.groupContainer)
        .then(border?.let { stroke -> Modifier.folderGroupOutline(position, radius, stroke) } ?: Modifier)
}

private fun Modifier.folderGroupOutline(
    position: FolderGroupPosition,
    radius: Dp,
    border: BorderStroke
): Modifier = drawWithCache {
    val strokePx = border.width.toPx()
    val stroke = Stroke(width = strokePx)
    val path = folderGroupOutlinePath(position, size, radius.toPx(), strokePx)
    onDrawBehind {
        drawPath(path = path, brush = border.brush, style = stroke)
    }
}

/**
 * The outline's centre line, inset by half the stroke so the whole line lands inside the
 * slice. Sides that continue into the next row run to the slice edge with a butt cap, so
 * neighbouring slices meet without a gap or an overlap.
 */
private fun folderGroupOutlinePath(
    position: FolderGroupPosition,
    size: Size,
    radiusPx: Float,
    strokePx: Float
): Path {
    val inset = strokePx / 2f
    val arcRadius = (radiusPx - inset).coerceAtLeast(0f)
    val left = inset
    val right = size.width - inset
    val top = inset
    val bottom = size.height - inset
    val bottomCornerY = size.height - radiusPx
    val rightCornerX = size.width - radiusPx
    return Path().apply {
        when (position) {
            FolderGroupPosition.SINGLE -> addRoundRect(
                RoundRect(
                    rect = Rect(left, top, right, bottom),
                    cornerRadius = CornerRadius(arcRadius)
                )
            )
            FolderGroupPosition.FIRST -> {
                moveTo(left, size.height)
                lineTo(left, radiusPx)
                arcTo(Rect(Offset(radiusPx, radiusPx), arcRadius), 180f, 90f, false)
                lineTo(rightCornerX, top)
                arcTo(Rect(Offset(rightCornerX, radiusPx), arcRadius), 270f, 90f, false)
                lineTo(right, size.height)
            }
            FolderGroupPosition.MIDDLE -> {
                moveTo(left, 0f)
                lineTo(left, size.height)
                moveTo(right, 0f)
                lineTo(right, size.height)
            }
            FolderGroupPosition.LAST -> {
                moveTo(left, 0f)
                lineTo(left, bottomCornerY)
                arcTo(Rect(Offset(radiusPx, bottomCornerY), arcRadius), 180f, -90f, false)
                lineTo(rightCornerX, bottom)
                arcTo(Rect(Offset(rightCornerX, bottomCornerY), arcRadius), 90f, -90f, false)
                lineTo(right, 0f)
            }
        }
    }
}
