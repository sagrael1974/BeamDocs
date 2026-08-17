package com.rafaelpaula.beamdocs.signatures.ui


import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive signature layer for **in-place signing**, built to drop into the
 * shared PDF viewer's `pageOverlay` slot. It fills the page cell and treats that
 * rect as the page coordinate space (percent placement), so the same viewer that
 * renders the document also hosts the signature — no second pager, no re-render,
 * no layout jump. Renders **only** the signature (the viewer owns the page bitmap
 * and its border). Drag to move, pinch or corner handles to resize; TalkBack and
 * the tethered nudge cluster cover the WCAG 2.2 SC 2.5.7 non-drag alternative.
 */
@Composable
internal fun SignatureOverlay(
    signatureBitmap: Bitmap,
    placement: SignaturePlacement,
    pageIndex: Int,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    onPageAspectRatio: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopStart
    ) {
        val density = LocalDensity.current
        val pageWidthPx = with(density) { maxWidth.toPx() }
        val pageHeightPx = with(density) { maxHeight.toPx() }
        if (pageWidthPx <= 0f || pageHeightPx <= 0f) return@BoxWithConstraints

        // The displayed page cell is the placement's reference frame; report its
        // aspect so the nudge policy can clamp the signature vertically.
        LaunchedEffect(pageWidthPx, pageHeightPx) {
            onPageAspectRatio(pageWidthPx / pageHeightPx)
        }

        val currentPlacement by rememberUpdatedState(placement)
        val signatureWidth = pageWidthPx * placement.widthPercent
        val signatureHeight = signatureWidth / signatureBitmap.width * signatureBitmap.height
        val x = (pageWidthPx * placement.xPercent).toInt()
        val y = (pageHeightPx * placement.yPercent).toInt()
        val signatureAspectRatio = signatureBitmap.width.toFloat() / signatureBitmap.height.toFloat()

        val overlayStateDescription = stringResource(
            R.string.signature_overlay_state,
            pageIndex + 1,
            (placement.xPercent * 100).roundToInt(),
            (placement.yPercent * 100).roundToInt()
        )
        val moveUpLabel = stringResource(R.string.signature_nudge_up)
        val moveDownLabel = stringResource(R.string.signature_nudge_down)
        val moveLeftLabel = stringResource(R.string.signature_nudge_left)
        val moveRightLabel = stringResource(R.string.signature_nudge_right)
        val growLabel = stringResource(R.string.signature_grow)
        val shrinkLabel = stringResource(R.string.signature_shrink)

        Box(
            modifier = Modifier
                .offset { IntOffset(x, y) }
                .semantics(mergeDescendants = true) {
                    contentDescription = overlayStateDescription
                    customActions = listOf(
                        CustomAccessibilityAction(moveUpLabel) {
                            onMoveSignature(SignatureNudgeDirection.Up); true
                        },
                        CustomAccessibilityAction(moveDownLabel) {
                            onMoveSignature(SignatureNudgeDirection.Down); true
                        },
                        CustomAccessibilityAction(moveLeftLabel) {
                            onMoveSignature(SignatureNudgeDirection.Left); true
                        },
                        CustomAccessibilityAction(moveRightLabel) {
                            onMoveSignature(SignatureNudgeDirection.Right); true
                        },
                        CustomAccessibilityAction(growLabel) {
                            onResizeSignature(SignatureScalePolicy.RESIZE_STEP_PERCENT); true
                        },
                        CustomAccessibilityAction(shrinkLabel) {
                            onResizeSignature(-SignatureScalePolicy.RESIZE_STEP_PERCENT); true
                        }
                    )
                }
                .pointerInput(pageWidthPx, pageHeightPx, signatureAspectRatio) {
                    detectTransformGestures(panZoomLock = true) { _, pan, zoom, _ ->
                        val basePlacement = currentPlacement
                        val oldWidth = pageWidthPx * basePlacement.widthPercent
                        val oldHeight = oldWidth / signatureAspectRatio
                        val newWidthPercent = SignatureScalePolicy.scaleWidth(
                            widthPercent = basePlacement.widthPercent,
                            zoomChange = zoom
                        )
                        val newWidth = pageWidthPx * newWidthPercent
                        val newHeight = newWidth / signatureAspectRatio
                        val newX = (
                            pageWidthPx * basePlacement.xPercent +
                                pan.x -
                                (newWidth - oldWidth) / 2f
                            ).coerceIn(0f, (pageWidthPx - newWidth).coerceAtLeast(0f))
                        val newY = (
                            pageHeightPx * basePlacement.yPercent +
                                pan.y -
                                (newHeight - oldHeight) / 2f
                            ).coerceIn(0f, (pageHeightPx - newHeight).coerceAtLeast(0f))
                        onPlacementChange(
                            basePlacement.copy(
                                xPercent = newX / pageWidthPx,
                                yPercent = newY / pageHeightPx,
                                widthPercent = newWidthPercent
                            )
                        )
                    }
                },
            contentAlignment = Alignment.TopStart
        ) {
            Image(
                bitmap = signatureBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(
                    with(density) { signatureWidth.toDp() },
                    with(density) { signatureHeight.toDp() }
                )
            )
            SignatureEditCorners(
                modifier = Modifier.size(
                    with(density) { signatureWidth.toDp() },
                    with(density) { signatureHeight.toDp() }
                ),
                onCornerDrag = { corner, dragAmount ->
                    val basePlacement = currentPlacement
                    val oldWidth = pageWidthPx * basePlacement.widthPercent
                    val oldHeight = oldWidth / signatureAspectRatio
                    val horizontalDelta = dragAmount.x * corner.horizontalDirection
                    val verticalDelta = dragAmount.y * corner.verticalDirection * signatureAspectRatio
                    val sizeDelta = if (abs(horizontalDelta) >= abs(verticalDelta)) {
                        horizontalDelta
                    } else {
                        verticalDelta
                    }
                    val newWidthPercent = SignatureScalePolicy.clampWidth(
                        (oldWidth + sizeDelta) / pageWidthPx
                    )
                    val newWidth = pageWidthPx * newWidthPercent
                    val newHeight = newWidth / signatureAspectRatio
                    val oldX = pageWidthPx * basePlacement.xPercent
                    val oldY = pageHeightPx * basePlacement.yPercent
                    val newX = if (corner.anchorsRight) {
                        oldX + oldWidth - newWidth
                    } else {
                        oldX
                    }.coerceIn(0f, (pageWidthPx - newWidth).coerceAtLeast(0f))
                    val newY = if (corner.anchorsBottom) {
                        oldY + oldHeight - newHeight
                    } else {
                        oldY
                    }.coerceIn(0f, (pageHeightPx - newHeight).coerceAtLeast(0f))
                    onPlacementChange(
                        basePlacement.copy(
                            xPercent = newX / pageWidthPx,
                            yPercent = newY / pageHeightPx,
                            widthPercent = newWidthPercent
                        )
                    )
                }
            )
        }

        // The handle bar hangs off the top-right corner of the selection frame, so it
        // reads as part of the selected object rather than as chrome floating over the
        // document. No flip-above/below: the only correction left is keeping it inside
        // the page cell, which matters at the top and left edges.
        var handleSize by remember { mutableStateOf(IntSize.Zero) }
        val gapPx = with(density) { BeamUi.space8.toPx() }
        val handleW = handleSize.width.toFloat()
        val handleH = handleSize.height.toFloat()
        val handleX = (x + signatureWidth - handleW)
            .coerceIn(0f, (pageWidthPx - handleW).coerceAtLeast(0f))
        val handleY = (y - gapPx - handleH)
            .coerceIn(0f, (pageHeightPx - handleH).coerceAtLeast(0f))
        Box(
            modifier = Modifier
                .offset { IntOffset(handleX.roundToInt(), handleY.roundToInt()) }
                .onSizeChanged { handleSize = it }
        ) {
            SignatureHandleBar(onResize = onResizeSignature)
        }
    }
}

@Composable
internal fun SignatureEditCorners(
    modifier: Modifier = Modifier,
    onCornerDrag: (SignatureEditCorner, Offset) -> Unit
) {
    val color = MaterialTheme.colorScheme.primary
    val knobFill = MaterialTheme.colorScheme.primary
    val knobInner = MaterialTheme.colorScheme.onPrimary
    Box(modifier = modifier) {
        // A full selection frame (like a familiar image/text box) with a prominent
        // grab knob at the bottom-right for resizing, and subtle dots at the other
        // corners. Reads clearly as "selected, drag the corner to resize".
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 1.5.dp.toPx()
            drawRect(
                color = color.copy(alpha = 0.9f),
                topLeft = Offset.Zero,
                size = size,
                style = Stroke(width = strokeWidth)
            )
            val subtleR = 3.dp.toPx()
            drawCircle(color.copy(alpha = 0.9f), subtleR, Offset(0f, 0f))
            drawCircle(color.copy(alpha = 0.9f), subtleR, Offset(size.width, 0f))
            drawCircle(color.copy(alpha = 0.9f), subtleR, Offset(0f, size.height))
            // Prominent resize knob (bottom-right).
            val knobR = 7.dp.toPx()
            drawCircle(knobInner, knobR + strokeWidth, Offset(size.width, size.height))
            drawCircle(knobFill, knobR, Offset(size.width, size.height))
        }

        SignatureEditCorner.values().forEach { corner ->
            Box(
                modifier = Modifier
                    .align(corner.alignment)
                    .size(BeamUi.minTouchTarget)
                    .pointerInput(corner) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onCornerDrag(corner, dragAmount)
                        }
                    }
            )
        }
    }
}

internal enum class SignatureEditCorner(
    val alignment: Alignment,
    val horizontalDirection: Float,
    val verticalDirection: Float,
    val anchorsRight: Boolean,
    val anchorsBottom: Boolean
) {
    TopStart(
        alignment = Alignment.TopStart,
        horizontalDirection = -1f,
        verticalDirection = -1f,
        anchorsRight = true,
        anchorsBottom = true
    ),
    TopEnd(
        alignment = Alignment.TopEnd,
        horizontalDirection = 1f,
        verticalDirection = -1f,
        anchorsRight = false,
        anchorsBottom = true
    ),
    BottomStart(
        alignment = Alignment.BottomStart,
        horizontalDirection = -1f,
        verticalDirection = 1f,
        anchorsRight = true,
        anchorsBottom = false
    ),
    BottomEnd(
        alignment = Alignment.BottomEnd,
        horizontalDirection = 1f,
        verticalDirection = 1f,
        anchorsRight = false,
        anchorsBottom = false
    )
}
