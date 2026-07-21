package com.rafaelpaula.beamdocs.documents.ui.list.home

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled

@Composable
internal fun HomeEmptyState(
    modifier: Modifier = Modifier,
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = BeamUi.space8)
    ) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            height = maxHeight,
            fontScale = LocalDensity.current.fontScale
        )
        val compactHeight = maxHeight < 560.dp || adaptivePolicy.isVeryLargeFontScale
        val sceneWidth = when {
            adaptivePolicy.isExtremeFontScale -> 260.dp
            compactHeight -> 286.dp
            else -> 344.dp
        }
        val titleStyle = if (adaptivePolicy.isExtremeFontScale) {
            MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 30.sp
            )
        } else {
            MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 25.sp,
                lineHeight = 31.sp
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SmartSnapHero(
                modifier = Modifier
                    .widthIn(max = sceneWidth)
                    .fillMaxWidth()
            )
            Spacer(Modifier.height(if (compactHeight) BeamUi.space20 else BeamUi.space24))
            HighlightedWelcomeTitle(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space12),
                style = titleStyle
            )
            Spacer(Modifier.height(BeamUi.space8))
            Text(
                text = stringResource(R.string.empty_welcome_body),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                maxLines = if (adaptivePolicy.isExtremeFontScale) 4 else 2,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
            )
            Spacer(Modifier.height(BeamUi.space24))
            Button(
                onClick = onScanClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .height(BeamUi.minTouchTarget)
            ) {
                Text(stringResource(R.string.scan_paper_document))
            }
            Spacer(Modifier.height(BeamUi.space8))
            OutlinedButton(
                onClick = onImportPdfClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .height(BeamUi.minTouchTarget)
            ) {
                Text(stringResource(R.string.import_pdf))
            }
            Spacer(Modifier.height(BeamUi.space24))
        }
    }
}

@Composable
private fun SmartSnapHero(
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val beamColors = BeamColors.current
    val animationProgress = remember { Animatable(0f) }
    val reducedMotionEnabled = rememberBeamReducedMotionEnabled()
    LaunchedEffect(reducedMotionEnabled) {
        if (reducedMotionEnabled) {
            animationProgress.snapTo(1f)
        } else {
            animationProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = BeamMotion.durationAmbientHomeEmpty)
            )
        }
    }
    val progress by animationProgress.asState()
    val documentAlpha = stagedProgress(progress, start = 0.06f, end = 0.15f)
    val documentEnter = stagedProgress(progress, start = 0.06f, end = 0.18f)
    val scanAlphaIn = stagedProgress(progress, start = 0.16f, end = 0.26f)
    val scanProgress = stagedProgress(progress, start = 0.28f, end = 0.64f)
    val badgeProgress = stagedProgress(progress, start = 0.62f, end = 0.70f)
    val documentY = (1f - documentEnter) * 18f
    val documentRotation = -1.4f + documentEnter * 1.4f
    val scanAlpha = scanAlphaIn.coerceIn(0f, 1f)
    val scanActionColor = beamColors.primary
    val scanSemanticColor = beamColors.secondary
    val scanSemanticContainer = beamColors.secondaryCont

    Box(
        modifier = modifier.aspectRatio(0.95f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
        ) {
            val width = size.width
            val height = size.height
            val centerX = width / 2f
            val paperWidth = width * 0.51f
            val paperHeight = paperWidth * 1.35f
            val paperLeft = centerX - paperWidth / 2f
            val paperTop = height * 0.18f + documentY
            val paperRect = Rect(
                offset = Offset(paperLeft, paperTop),
                size = Size(paperWidth, paperHeight)
            )
            val cornerInsetX = width * 0.11f
            val cornerTop = height * 0.12f
            val cornerBottom = (paperRect.bottom + height * 0.07f).coerceAtMost(height * 0.9f)
            val cornerSize = width * 0.1f
            val cornerStrokeWidth = 4.dp.toPx()
            val cornerColor = colorScheme.onSurface.copy(alpha = 0.5f)
            val cornerProgress = stagedProgress(progress, start = 0.08f, end = 0.24f)
            val scanY = paperTop + paperHeight * 0.08f + scanProgress * (paperHeight * 0.8f)
            val baseCenterY = (paperRect.bottom + height * 0.07f).coerceAtMost(height * 0.9f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(scanActionColor.copy(alpha = 0.26f), Color.Transparent),
                    center = Offset(centerX, baseCenterY),
                    radius = width * 0.36f
                ),
                radius = width * 0.36f,
                center = Offset(centerX, baseCenterY),
                alpha = 0.72f
            )
            drawOval(
                color = scanActionColor.copy(alpha = 0.26f),
                topLeft = Offset(centerX - width * 0.34f, baseCenterY - height * 0.045f),
                size = Size(width * 0.68f, height * 0.11f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            )
            drawOval(
                color = scanActionColor.copy(alpha = 0.18f),
                topLeft = Offset(centerX - width * 0.43f, baseCenterY - height * 0.06f),
                size = Size(width * 0.86f, height * 0.14f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            )

            drawScannerCorners(
                left = cornerInsetX,
                right = width - cornerInsetX,
                top = cornerTop,
                bottom = cornerBottom,
                size = cornerSize,
                color = cornerColor,
                progress = cornerProgress,
                strokeWidth = cornerStrokeWidth
            )

            rotate(degrees = documentRotation, pivot = paperRect.center) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.97f),
                            scanActionColor.copy(alpha = 0.10f),
                            scanSemanticContainer.copy(alpha = 0.95f)
                        ),
                        start = paperRect.topLeft,
                        end = paperRect.bottomRight
                    ),
                    topLeft = paperRect.topLeft,
                    size = paperRect.size,
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    alpha = documentAlpha
                )
                drawFold(
                    rect = paperRect,
                    color = Color.White.copy(alpha = 0.62f * documentAlpha)
                )
                drawPaperContent(
                    rect = paperRect,
                    alpha = documentAlpha,
                    lineColor = scanSemanticColor.copy(alpha = 0.26f),
                    imageColor = scanSemanticColor.copy(alpha = 0.28f),
                    imageDetailColor = scanSemanticColor
                )
            }

            if (scanAlpha > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            scanActionColor.copy(alpha = 0.24f * scanAlpha),
                            Color.Transparent
                        ),
                        startY = scanY,
                        endY = scanY + paperHeight * 0.34f
                    ),
                    topLeft = Offset(paperLeft, scanY),
                    size = Size(paperWidth, paperHeight * 0.34f)
                )
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            scanActionColor.copy(alpha = 0.9f * scanAlpha),
                            scanSemanticColor.copy(alpha = scanAlpha),
                            scanActionColor.copy(alpha = 0.9f * scanAlpha),
                            Color.Transparent
                        )
                    ),
                    start = Offset(width * 0.05f, scanY),
                    end = Offset(width * 0.95f, scanY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = scanSemanticColor.copy(alpha = scanAlpha),
                    radius = 8.dp.toPx(),
                    center = Offset(width * 0.92f, scanY)
                )
            }
        }

        PdfReadyBadge(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = 82.dp, y = 88.dp)
                .graphicsLayer {
                    alpha = badgeProgress
                    translationY = (1f - badgeProgress) * 10.dp.toPx()
                    scaleX = 0.98f + badgeProgress * 0.02f
                    scaleY = 0.98f + badgeProgress * 0.02f
                }
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawScannerCorners(
    left: Float,
    right: Float,
    top: Float,
    bottom: Float,
    size: Float,
    color: Color,
    progress: Float,
    strokeWidth: Float
) {
    val topLeft = staggeredCornerProgress(progress, index = 0)
    val topRight = staggeredCornerProgress(progress, index = 1)
    val bottomLeft = staggeredCornerProgress(progress, index = 2)
    val bottomRight = staggeredCornerProgress(progress, index = 3)
    drawCorner(
        anchor = Offset(left, top),
        horizontalEnd = Offset(left + size, top),
        verticalEnd = Offset(left, top + size),
        color = color,
        progress = topLeft,
        strokeWidth = strokeWidth
    )
    drawCorner(
        anchor = Offset(right, top),
        horizontalEnd = Offset(right - size, top),
        verticalEnd = Offset(right, top + size),
        color = color,
        progress = topRight,
        strokeWidth = strokeWidth
    )
    drawCorner(
        anchor = Offset(left, bottom),
        horizontalEnd = Offset(left + size, bottom),
        verticalEnd = Offset(left, bottom - size),
        color = color,
        progress = bottomLeft,
        strokeWidth = strokeWidth
    )
    drawCorner(
        anchor = Offset(right, bottom),
        horizontalEnd = Offset(right - size, bottom),
        verticalEnd = Offset(right, bottom - size),
        color = color,
        progress = bottomRight,
        strokeWidth = strokeWidth
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCorner(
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
    val visibleColor = color.copy(alpha = color.alpha * progress)
    val cornerRadius = minOf(
        strokeWidth * 1.9f,
        kotlin.math.abs(horizontal.x - anchor.x) * 0.5f,
        kotlin.math.abs(vertical.y - anchor.y) * 0.5f
    )
    val horizontalDir = Offset(
        x = if (horizontal.x >= anchor.x) 1f else -1f,
        y = 0f
    )
    val verticalDir = Offset(
        x = 0f,
        y = if (vertical.y >= anchor.y) 1f else -1f
    )
    val verticalJoin = Offset(
        x = anchor.x + verticalDir.x * cornerRadius,
        y = anchor.y + verticalDir.y * cornerRadius
    )
    val horizontalJoin = Offset(
        x = anchor.x + horizontalDir.x * cornerRadius,
        y = anchor.y + horizontalDir.y * cornerRadius
    )
    val path = Path().apply {
        moveTo(vertical.x, vertical.y)
        lineTo(verticalJoin.x, verticalJoin.y)
        quadraticTo(anchor.x, anchor.y, horizontalJoin.x, horizontalJoin.y)
        lineTo(horizontal.x, horizontal.y)
    }
    drawPath(
        path = path,
        color = visibleColor,
        style = androidx.compose.ui.graphics.drawscope.Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )
    )
}

private fun staggeredCornerProgress(
    progress: Float,
    index: Int
): Float {
    val stagger = index * 0.16f
    val raw = ((progress - stagger) / 0.56f).coerceIn(0f, 1f)
    return raw * raw * (3f - 2f * raw)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFold(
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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPaperContent(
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
        center = Offset(imageRect.left + imageRect.width * 0.28f, imageRect.top + imageRect.height * 0.24f)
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

@Composable
private fun PdfReadyBadge(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(BeamRadius.lg),
        color = BeamSurface.surface.copy(alpha = 0.92f),
        border = androidx.compose.foundation.BorderStroke(
            width = BeamUi.borderThin,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.56f)
        ),
        tonalElevation = 0.dp,
        shadowElevation = 8.dp
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "PDF",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "Ready",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Spacer(Modifier.size(BeamUi.space8))
            Box(
                modifier = Modifier
                    .size(BeamUi.space32)
                    .clip(RoundedCornerShape(BeamRadius.pill))
                    .border(
                        width = BeamUi.borderThin,
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(BeamRadius.pill)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = BeamIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
        }
    }
}

@Composable
private fun HighlightedWelcomeTitle(
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier
) {
    val prefix = stringResource(R.string.empty_welcome_title_prefix)
    val accent = stringResource(R.string.empty_welcome_title_accent)
    Text(
        text = buildAnnotatedString {
            append(prefix)
            append(" ")
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                append(accent)
            }
        },
        color = MaterialTheme.colorScheme.onSurface,
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 3,
        overflow = TextOverflow.Clip,
        modifier = modifier
    )
}

private fun stagedProgress(
    progress: Float,
    start: Float,
    end: Float
): Float {
    val raw = ((progress - start) / (end - start)).coerceIn(0f, 1f)
    return raw * raw * (3f - 2f * raw)
}
