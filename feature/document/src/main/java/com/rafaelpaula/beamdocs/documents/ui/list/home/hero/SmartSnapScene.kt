package com.rafaelpaula.beamdocs.documents.ui.list.home.hero

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/**
 * The staged animation values of the home hero illustration, derived from one 0..1 progress. Pure,
 * so the staging can be checked without rendering the canvas.
 */
internal data class SmartSnapScene(
    val progress: Float,
    val documentAlpha: Float,
    val documentEnter: Float,
    val scanAlpha: Float,
    val scanProgress: Float,
    val badgeProgress: Float
) {
    val documentY: Float get() = (1f - documentEnter) * 18f

    val documentRotation: Float get() = -1.4f + documentEnter * 1.4f
}

internal fun smartSnapSceneOf(progress: Float): SmartSnapScene = SmartSnapScene(
    progress = progress,
    documentAlpha = stagedProgress(progress, start = 0.06f, end = 0.15f),
    documentEnter = stagedProgress(progress, start = 0.06f, end = 0.18f),
    scanAlpha = stagedProgress(progress, start = 0.16f, end = 0.26f).coerceIn(0f, 1f),
    scanProgress = stagedProgress(progress, start = 0.28f, end = 0.64f),
    badgeProgress = stagedProgress(progress, start = 0.62f, end = 0.70f)
)

/** Colors the hero illustration draws with, resolved from the theme by the caller. */
internal data class SmartSnapPalette(
    val cornerColor: Color,
    val actionColor: Color,
    val semanticColor: Color,
    val semanticContainer: Color
)

internal fun DrawScope.drawSmartSnapScene(
    scene: SmartSnapScene,
    palette: SmartSnapPalette
) {
    val width = size.width
    val height = size.height
    val centerX = width / 2f
    val paperWidth = width * 0.51f
    val paperHeight = paperWidth * 1.35f
    val paperRect = Rect(
        offset = Offset(centerX - paperWidth / 2f, height * 0.18f + scene.documentY),
        size = Size(paperWidth, paperHeight)
    )
    val baseCenterY = (paperRect.bottom + height * 0.07f).coerceAtMost(height * 0.9f)

    drawScanBase(
        center = Offset(centerX, baseCenterY),
        color = palette.actionColor
    )
    drawScannerCorners(
        left = width * 0.11f,
        right = width - width * 0.11f,
        top = height * 0.12f,
        bottom = baseCenterY,
        size = width * 0.1f,
        color = palette.cornerColor,
        progress = stagedProgress(scene.progress, start = 0.08f, end = 0.24f),
        strokeWidth = 4.dp.toPx()
    )
    rotate(degrees = scene.documentRotation, pivot = paperRect.center) {
        drawScannedPaper(paperRect, scene.documentAlpha, palette)
    }
    if (scene.scanAlpha > 0f) {
        drawScanBeam(
            paperRect = paperRect,
            scanY = paperRect.top + paperHeight * 0.08f + scene.scanProgress * (paperHeight * 0.8f),
            alpha = scene.scanAlpha,
            palette = palette
        )
    }
}

private fun DrawScope.drawScanBase(
    center: Offset,
    color: Color
) {
    val width = size.width
    val height = size.height
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.26f), Color.Transparent),
            center = center,
            radius = width * 0.36f
        ),
        radius = width * 0.36f,
        center = center,
        alpha = 0.72f
    )
    drawOval(
        color = color.copy(alpha = 0.26f),
        topLeft = Offset(center.x - width * 0.34f, center.y - height * 0.045f),
        size = Size(width * 0.68f, height * 0.11f),
        style = Stroke(width = 1.dp.toPx())
    )
    drawOval(
        color = color.copy(alpha = 0.18f),
        topLeft = Offset(center.x - width * 0.43f, center.y - height * 0.06f),
        size = Size(width * 0.86f, height * 0.14f),
        style = Stroke(width = 1.dp.toPx())
    )
}

private fun DrawScope.drawScannedPaper(
    rect: Rect,
    alpha: Float,
    palette: SmartSnapPalette
) {
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.97f),
                palette.actionColor.copy(alpha = 0.10f),
                palette.semanticContainer.copy(alpha = 0.95f)
            ),
            start = rect.topLeft,
            end = rect.bottomRight
        ),
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(18.dp.toPx()),
        alpha = alpha
    )
    drawFold(
        rect = rect,
        color = Color.White.copy(alpha = 0.62f * alpha)
    )
    drawPaperContent(
        rect = rect,
        alpha = alpha,
        lineColor = palette.semanticColor.copy(alpha = 0.26f),
        imageColor = palette.semanticColor.copy(alpha = 0.28f),
        imageDetailColor = palette.semanticColor
    )
}

private fun DrawScope.drawScanBeam(
    paperRect: Rect,
    scanY: Float,
    alpha: Float,
    palette: SmartSnapPalette
) {
    val width = size.width
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                palette.actionColor.copy(alpha = 0.24f * alpha),
                Color.Transparent
            ),
            startY = scanY,
            endY = scanY + paperRect.height * 0.34f
        ),
        topLeft = Offset(paperRect.left, scanY),
        size = Size(paperRect.width, paperRect.height * 0.34f)
    )
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                palette.actionColor.copy(alpha = 0.9f * alpha),
                palette.semanticColor.copy(alpha = alpha),
                palette.actionColor.copy(alpha = 0.9f * alpha),
                Color.Transparent
            )
        ),
        start = Offset(width * 0.05f, scanY),
        end = Offset(width * 0.95f, scanY),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = palette.semanticColor.copy(alpha = alpha),
        radius = 8.dp.toPx(),
        center = Offset(width * 0.92f, scanY)
    )
}

private fun DrawScope.drawScannerCorners(
    left: Float,
    right: Float,
    top: Float,
    bottom: Float,
    size: Float,
    color: Color,
    progress: Float,
    strokeWidth: Float
) {
    drawCorner(
        anchor = Offset(left, top),
        horizontalEnd = Offset(left + size, top),
        verticalEnd = Offset(left, top + size),
        color = color,
        progress = staggeredCornerProgress(progress, index = 0),
        strokeWidth = strokeWidth
    )
    drawCorner(
        anchor = Offset(right, top),
        horizontalEnd = Offset(right - size, top),
        verticalEnd = Offset(right, top + size),
        color = color,
        progress = staggeredCornerProgress(progress, index = 1),
        strokeWidth = strokeWidth
    )
    drawCorner(
        anchor = Offset(left, bottom),
        horizontalEnd = Offset(left + size, bottom),
        verticalEnd = Offset(left, bottom - size),
        color = color,
        progress = staggeredCornerProgress(progress, index = 2),
        strokeWidth = strokeWidth
    )
    drawCorner(
        anchor = Offset(right, bottom),
        horizontalEnd = Offset(right - size, bottom),
        verticalEnd = Offset(right, bottom - size),
        color = color,
        progress = staggeredCornerProgress(progress, index = 3),
        strokeWidth = strokeWidth
    )
}

private fun DrawScope.drawCorner(
    anchor: Offset,
    horizontalEnd: Offset,
    verticalEnd: Offset,
    color: Color,
    progress: Float,
    strokeWidth: Float
) {
    if (progress <= 0f) return
    val eased = 0.94f + progress * 0.06f
    val horizontal = Offset(
        x = anchor.x + (horizontalEnd.x - anchor.x) * progress * eased,
        y = anchor.y + (horizontalEnd.y - anchor.y) * progress * eased
    )
    val vertical = Offset(
        x = anchor.x + (verticalEnd.x - anchor.x) * progress * eased,
        y = anchor.y + (verticalEnd.y - anchor.y) * progress * eased
    )
    val cornerRadius = minOf(
        strokeWidth * 1.9f,
        kotlin.math.abs(horizontal.x - anchor.x) * 0.5f,
        kotlin.math.abs(vertical.y - anchor.y) * 0.5f
    )
    val verticalJoin = Offset(
        x = anchor.x,
        y = anchor.y + (if (vertical.y >= anchor.y) 1f else -1f) * cornerRadius
    )
    val horizontalJoin = Offset(
        x = anchor.x + (if (horizontal.x >= anchor.x) 1f else -1f) * cornerRadius,
        y = anchor.y
    )
    val path = Path().apply {
        moveTo(vertical.x, vertical.y)
        lineTo(verticalJoin.x, verticalJoin.y)
        quadraticTo(anchor.x, anchor.y, horizontalJoin.x, horizontalJoin.y)
        lineTo(horizontal.x, horizontal.y)
    }
    drawPath(
        path = path,
        color = color.copy(alpha = color.alpha * progress),
        style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

private fun DrawScope.drawFold(
    rect: Rect,
    color: Color
) {
    val fold = Path().apply {
        moveTo(rect.right - rect.width * 0.24f, rect.top)
        lineTo(rect.right, rect.top)
        lineTo(rect.right, rect.top + rect.height * 0.24f)
        close()
    }
    drawPath(path = fold, color = color)
}

private fun DrawScope.drawPaperContent(
    rect: Rect,
    alpha: Float,
    lineColor: Color,
    imageColor: Color,
    imageDetailColor: Color
) {
    val lineHeight = 9.dp.toPx()
    val radius = CornerRadius(999f)
    val startX = rect.left + rect.width * 0.22f
    var y = rect.top + rect.height * 0.22f
    listOf(0.42f, 0.62f, 0.78f, 0.7f).forEach { fraction ->
        drawRoundRect(
            color = lineColor.copy(alpha = lineColor.alpha * alpha),
            topLeft = Offset(startX, y),
            size = Size(rect.width * fraction, lineHeight),
            cornerRadius = radius
        )
        y += rect.height * 0.12f
    }

    val imageRect = Rect(
        offset = Offset(rect.left + rect.width * 0.2f, rect.top + rect.height * 0.58f),
        size = Size(rect.width * 0.33f, rect.height * 0.27f)
    )
    drawRoundRect(
        color = imageColor.copy(alpha = imageColor.alpha * alpha),
        topLeft = imageRect.topLeft,
        size = imageRect.size,
        cornerRadius = CornerRadius(8.dp.toPx())
    )
    val mountain = Path().apply {
        moveTo(imageRect.left + imageRect.width * 0.18f, imageRect.bottom - imageRect.height * 0.18f)
        lineTo(imageRect.left + imageRect.width * 0.42f, imageRect.top + imageRect.height * 0.52f)
        lineTo(imageRect.left + imageRect.width * 0.55f, imageRect.bottom - imageRect.height * 0.26f)
        lineTo(imageRect.left + imageRect.width * 0.68f, imageRect.top + imageRect.height * 0.42f)
        lineTo(imageRect.right - imageRect.width * 0.1f, imageRect.bottom - imageRect.height * 0.18f)
        close()
    }
    drawPath(path = mountain, color = imageDetailColor.copy(alpha = 0.46f * alpha))
    drawCircle(
        color = imageDetailColor.copy(alpha = 0.34f * alpha),
        radius = imageRect.width * 0.09f,
        center = Offset(
            imageRect.left + imageRect.width * 0.28f,
            imageRect.top + imageRect.height * 0.24f
        )
    )

    val sideX = rect.left + rect.width * 0.6f
    var sideY = imageRect.top + rect.height * 0.02f
    listOf(0.32f, 0.42f, 0.36f).forEach { fraction ->
        drawRoundRect(
            color = lineColor.copy(alpha = lineColor.alpha * alpha),
            topLeft = Offset(sideX, sideY),
            size = Size(rect.width * fraction, lineHeight),
            cornerRadius = radius
        )
        sideY += rect.height * 0.1f
    }
    drawRoundRect(
        color = lineColor.copy(alpha = lineColor.alpha * alpha),
        topLeft = Offset(rect.left + rect.width * 0.2f, rect.bottom - rect.height * 0.16f),
        size = Size(rect.width * 0.72f, lineHeight),
        cornerRadius = radius
    )
}

internal fun staggeredCornerProgress(
    progress: Float,
    index: Int
): Float {
    val stagger = index * 0.16f
    val raw = ((progress - stagger) / 0.56f).coerceIn(0f, 1f)
    return raw * raw * (3f - 2f * raw)
}

internal fun stagedProgress(
    progress: Float,
    start: Float,
    end: Float
): Float {
    val raw = ((progress - start) / (end - start)).coerceIn(0f, 1f)
    return raw * raw * (3f - 2f * raw)
}
