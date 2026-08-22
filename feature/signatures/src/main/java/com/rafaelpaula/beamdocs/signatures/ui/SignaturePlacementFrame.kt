package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureEditCorner
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePageFrame
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePlacementGestures
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import kotlin.math.roundToInt

/**
 * The movable, resizable signature itself: the image, its selection frame with the
 * corner handles, the transform gestures and the TalkBack alternatives to them.
 *
 * Both signing surfaces host this — the standalone [SigningPage] inside its own
 * page bitmap, and [SignatureOverlay] inside the shared viewer's page cell — so
 * placement behaves identically in the two entry points instead of each carrying
 * its own copy of the same gesture and accessibility wiring. The host owns the page
 * rectangle and passes it as [pageSizePx]; everything here is expressed against it.
 */
@Composable
internal fun SignaturePlacementFrame(
    signatureBitmap: Bitmap,
    placement: SignaturePlacement,
    pageIndex: Int,
    pageSizePx: Size,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val frame = SignaturePageFrame(
        widthPx = pageSizePx.width,
        heightPx = pageSizePx.height,
        signatureAspectRatio = signatureBitmap.width.toFloat() / signatureBitmap.height.toFloat()
    )
    // Gestures run in a pointer-input scope that outlives a single placement value,
    // so they must read the latest one rather than the one captured at setup.
    val currentPlacement by rememberUpdatedState(placement)
    val signatureWidth = frame.widthPx * placement.widthPercent
    val signatureHeight = signatureWidth / frame.signatureAspectRatio
    val signatureSize = with(density) {
        Modifier.size(signatureWidth.toDp(), signatureHeight.toDp())
    }
    val x = (frame.widthPx * placement.xPercent).toInt()
    val y = (frame.heightPx * placement.yPercent).toInt()

    Box(
        modifier = modifier
            .offset { IntOffset(x, y) }
            // Touch/hit rectangle equals the graphic rectangle the clamp uses, so the
            // two stay in sync (fixes the sizeIn-vs-clamp mismatch). The 48dp corner
            // handles and the a11y actions cover small signatures.
            .signaturePlacementSemantics(
                placement = placement,
                pageIndex = pageIndex,
                onMoveSignature = onMoveSignature,
                onResizeSignature = onResizeSignature
            )
            .pointerInput(frame) {
                detectTransformGestures(panZoomLock = true) { _, pan, zoom, _ ->
                    onPlacementChange(
                        SignaturePlacementGestures.transform(
                            placement = currentPlacement,
                            frame = frame,
                            panX = pan.x,
                            panY = pan.y,
                            zoomChange = zoom
                        )
                    )
                }
            },
        contentAlignment = Alignment.TopStart
    ) {
        Image(
            bitmap = signatureBitmap.asImageBitmap(),
            contentDescription = null,
            modifier = signatureSize
        )
        SignatureEditCorners(
            modifier = signatureSize,
            onCornerDrag = { corner, dragAmount ->
                onPlacementChange(
                    SignaturePlacementGestures.cornerDrag(
                        placement = currentPlacement,
                        frame = frame,
                        corner = corner,
                        dragX = dragAmount.x,
                        dragY = dragAmount.y
                    )
                )
            }
        )
    }
}

/**
 * Screen-reader state plus the drag-free alternatives (WCAG 2.2 SC 2.5.7). The
 * description reads the current placement, so it re-announces as the signature moves.
 */
@Composable
private fun Modifier.signaturePlacementSemantics(
    placement: SignaturePlacement,
    pageIndex: Int,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit
): Modifier {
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
    return semantics(mergeDescendants = true) {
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

/** Where a corner's touch target sits in the selection frame. */
private val SignatureEditCorner.alignment: Alignment
    get() = when (this) {
        SignatureEditCorner.TopStart -> Alignment.TopStart
        SignatureEditCorner.TopEnd -> Alignment.TopEnd
        SignatureEditCorner.BottomStart -> Alignment.BottomStart
        SignatureEditCorner.BottomEnd -> Alignment.BottomEnd
    }
