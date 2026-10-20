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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureGrabPolicy
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePageFrame
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy

/**
 * One movable, resizable object on the page - the signature or a text, date or check
 * element: its image, the selection frame with the resize handle when it is selected,
 * the drag and pinch gestures and the TalkBack alternatives to them.
 *
 * [SignatureOverlay] hosts one of these per element inside the shared viewer's page
 * cell, in stacking order, so the topmost element takes a touch first. The host owns
 * the page rectangle and passes it in [page]; everything here is expressed against it.
 *
 * The frame sits inside the page's zoom, [SigningPageContext.scale]. Three things keep their size on the
 * screen rather than on the page, each divided by it: the touch target (at least
 * [BeamUi.minTouchTarget] on screen, and no larger), the handle's reach and the drawn
 * frame - its stroke and knob. The frame still hugs the zoomed element. [image] is null while a text element's image is still rendering; the
 * box, the gestures and the semantics are there already.
 */
@Composable
internal fun SigningElementFrame(
    element: SigningElement,
    image: Bitmap?,
    selected: Boolean,
    page: SigningPageContext,
    labels: SigningElementLabels,
    actions: SigningElementActions,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val pageSizePx = page.sizePx
    val scale = page.scale
    val frame = SignaturePageFrame(
        widthPx = pageSizePx.width,
        heightPx = pageSizePx.height,
        signatureAspectRatio = element.aspectRatio,
        bounds = element.sizeBounds
    )
    val id = element.id
    // Gestures run in a pointer-input scope that outlives a single placement value,
    // so they must read the latest one rather than the one captured at setup.
    val currentPlacement by rememberUpdatedState(element.placement)
    val currentSelected by rememberUpdatedState(selected)
    val currentScale by rememberUpdatedState(scale)
    val minTouchPx = with(density) { BeamUi.minTouchTarget.toPx() } / scale
    val handleInsetPx = with(density) { SignatureHandleInset.toPx() } / scale
    val zones = SignatureGrabPolicy.zones(
        placement = element.placement,
        frame = frame,
        minTouchPx = minTouchPx,
        handleInsetPx = handleInsetPx
    )
    val bounds = zones.touchBounds
    val boundsX = bounds.left.toInt()
    val boundsY = bounds.top.toInt()
    val imageX = zones.signature.left.toInt()
    val imageY = zones.signature.top.toInt()

    // The hit rectangle is the grab area, not the image: a small element answers a
    // touch across at least the minimum touch target and the handle's outward reach,
    // while the clamp and the saved placement still use the image rectangle.
    Box(
        modifier = modifier
            .offset { IntOffset(boundsX, boundsY) }
            .size(with(density) { DpSize(bounds.width.toDp(), bounds.height.toDp()) })
            .signingElementSemantics(
                selected = selected,
                labels = labels,
                onSelect = { actions.onSelect(id) },
                onMove = { actions.onMove(id, it) },
                onResize = { actions.onResize(id, it) }
            )
            .signatureGrabGestures(
                frame = frame,
                ownership = page.ownership,
                scale = { currentScale },
                placement = { currentPlacement },
                canResize = { currentSelected },
                minTouchPx = minTouchPx,
                handleInsetPx = handleInsetPx,
                onGrab = { actions.onSelect(id) },
                onPlacementChange = { actions.onPlace(id, it) }
            ),
        contentAlignment = Alignment.TopStart
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(imageX - boundsX, imageY - boundsY) }
                .size(
                    with(density) {
                        DpSize(zones.signature.width.toDp(), zones.signature.height.toDp())
                    }
                )
        ) {
            if (image != null) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (selected) SignatureSelectionFrame(scale = scale, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * The page an element frame lives on: its size in the overlay's (unzoomed) pixels, the
 * page's zoom around the overlay and the overlay's [SigningGestureOwnership], under
 * which a gesture the frame starts is its own.
 */
internal class SigningPageContext(
    val sizePx: Size,
    val scale: Float,
    val ownership: SigningGestureOwnership
)

/** What one element's frame reports back, each keyed by the element's id. */
internal class SigningElementActions(
    val onSelect: (Long) -> Unit,
    val onPlace: (Long, SignaturePlacement) -> Unit,
    val onMove: (Long, SignatureNudgeDirection) -> Unit,
    val onResize: (Long, Float) -> Unit
)

/**
 * Screen-reader state plus the drag-free alternatives (WCAG 2.2 SC 2.5.7). The
 * description reads the current placement, so it re-announces as the element moves;
 * a double tap selects it, which brings up its handle.
 */
private fun Modifier.signingElementSemantics(
    selected: Boolean,
    labels: SigningElementLabels,
    onSelect: () -> Unit,
    onMove: (SignatureNudgeDirection) -> Unit,
    onResize: (Float) -> Unit
): Modifier = semantics(mergeDescendants = true) {
    contentDescription = labels.description
    this.selected = selected
    onClick(label = labels.select) { onSelect(); true }
    customActions = listOf(
        CustomAccessibilityAction(labels.moveUp) { onMove(SignatureNudgeDirection.Up); true },
        CustomAccessibilityAction(labels.moveDown) { onMove(SignatureNudgeDirection.Down); true },
        CustomAccessibilityAction(labels.moveLeft) { onMove(SignatureNudgeDirection.Left); true },
        CustomAccessibilityAction(labels.moveRight) { onMove(SignatureNudgeDirection.Right); true },
        CustomAccessibilityAction(labels.grow) {
            onResize(SignatureScalePolicy.RESIZE_STEP_PERCENT); true
        },
        CustomAccessibilityAction(labels.shrink) {
            onResize(-SignatureScalePolicy.RESIZE_STEP_PERCENT); true
        }
    )
}

/**
 * A selection frame with a single knob at the bottom-end corner. The knob is the only
 * resize affordance, so no other corner is marked: a dot there would suggest a handle
 * that does not exist. Drawing only — the touch areas come from [SignatureGrabPolicy].
 * Stroke and knob are divided by the page's [scale], so they look the same at any zoom.
 */
@Composable
private fun SignatureSelectionFrame(scale: Float, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val knobInner = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier = modifier) {
        val strokeWidth = 1.5.dp.toPx() / scale
        drawRect(
            color = color.copy(alpha = 0.9f),
            topLeft = Offset.Zero,
            size = size,
            style = Stroke(width = strokeWidth)
        )
        val knobR = 7.dp.toPx() / scale
        drawCircle(knobInner, knobR + strokeWidth, Offset(size.width, size.height))
        drawCircle(color, knobR, Offset(size.width, size.height))
    }
}

/** How far the resize handle's touch area reaches into the image from its corner. */
private val SignatureHandleInset = BeamUi.space12
