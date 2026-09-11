package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureGrabPolicy
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePageFrame
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import kotlin.math.roundToInt

/**
 * The movable, resizable signature itself: the image, its selection frame with the
 * resize handle, the drag and pinch gestures and the TalkBack alternatives to them.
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
    val minTouchPx = with(density) { BeamUi.minTouchTarget.toPx() }
    val handleInsetPx = with(density) { SignatureHandleInset.toPx() }
    val zones = SignatureGrabPolicy.zones(
        placement = placement,
        frame = frame,
        minTouchPx = minTouchPx,
        handleInsetPx = handleInsetPx
    )
    val bounds = zones.touchBounds
    val boundsX = bounds.left.toInt()
    val boundsY = bounds.top.toInt()
    val signatureX = zones.signature.left.toInt()
    val signatureY = zones.signature.top.toInt()

    // The hit rectangle is the grab area, not the image: a small signature answers a
    // touch across at least the minimum touch target and the handle's outward reach,
    // while the clamp and the saved placement still use the image rectangle.
    Box(
        modifier = modifier
            .offset { IntOffset(boundsX, boundsY) }
            .size(with(density) { DpSize(bounds.width.toDp(), bounds.height.toDp()) })
            .signaturePlacementSemantics(
                placement = placement,
                pageIndex = pageIndex,
                onMoveSignature = onMoveSignature,
                onResizeSignature = onResizeSignature
            )
            .signatureGrabGestures(
                frame = frame,
                placement = { currentPlacement },
                minTouchPx = minTouchPx,
                handleInsetPx = handleInsetPx,
                onPlacementChange = onPlacementChange
            ),
        contentAlignment = Alignment.TopStart
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(signatureX - boundsX, signatureY - boundsY) }
                .size(
                    with(density) {
                        DpSize(zones.signature.width.toDp(), zones.signature.height.toDp())
                    }
                )
        ) {
            Image(
                bitmap = signatureBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
            SignatureSelectionFrame(modifier = Modifier.fillMaxSize())
        }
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

/**
 * A selection frame with a single knob at the bottom-end corner. The knob is the only
 * resize affordance, so no other corner is marked: a dot there would suggest a handle
 * that does not exist. Drawing only — the touch areas come from [SignatureGrabPolicy].
 */
@Composable
private fun SignatureSelectionFrame(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val knobInner = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier = modifier) {
        val strokeWidth = 1.5.dp.toPx()
        drawRect(
            color = color.copy(alpha = 0.9f),
            topLeft = Offset.Zero,
            size = size,
            style = Stroke(width = strokeWidth)
        )
        val knobR = 7.dp.toPx()
        drawCircle(knobInner, knobR + strokeWidth, Offset(size.width, size.height))
        drawCircle(color, knobR, Offset(size.width, size.height))
    }
}

/** How far the resize handle's touch area reaches into the image from its corner. */
private val SignatureHandleInset = BeamUi.space12
