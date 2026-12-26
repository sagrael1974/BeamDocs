package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onLayoutRectChanged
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
import androidx.compose.ui.unit.toRect
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSigningOnPaper
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.ResizeFactor
import com.rafaelpaula.beamdocs.signatures.policy.ResizeReach
import com.rafaelpaula.beamdocs.signatures.policy.SignatureFrameMetrics
import com.rafaelpaula.beamdocs.signatures.policy.SignatureGrabPolicy
import com.rafaelpaula.beamdocs.signatures.policy.SignatureGrabZones
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePageFrame

/**
 * One movable, resizable object on the page - the signature or a text, date or check
 * element: its image, the selection frame with the resize handle when it is selected,
 * the drag and pinch gestures and the TalkBack alternatives to them.
 *
 * [SignatureOverlay] hosts one of these per element inside the shared viewer's page
 * cell, in stacking order, so the topmost element takes a touch first. The host owns
 * the page rectangle and passes it in [page]; everything here is expressed against it.
 *
 * The frame sits inside the page's zoom, [SigningPageContext.scale]. Its sizes keep
 * their size on the screen rather than on the page, each divided by it: the touch
 * target (at least [BeamUi.minTouchTarget] on screen, and no larger), the gap between
 * the image and the drawn frame, the frame's stroke and the knob. The frame still
 * follows the zoomed element. [image] is null while a text element's image is still
 * rendering; the box, the gestures and the semantics are there already.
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
    val metrics = SignatureFrameStyle.metrics(density.density, scale)
    val zones = SignatureGrabPolicy.zones(
        placement = element.placement,
        frame = frame,
        metrics = metrics
    )
    val bounds = zones.hitBounds(selected)
    val boundsX = bounds.left.toInt()
    val boundsY = bounds.top.toInt()
    val imageX = zones.signature.left.toInt()
    val imageY = zones.signature.top.toInt()

    // The hit rectangle is the grab area, not the image: a small element answers a
    // touch across at least the minimum touch target, and a selected one also across
    // its frame and the knob's touch area, while the clamp and the saved placement
    // still use the image rectangle.
    Box(
        modifier = modifier
            .offset { IntOffset(boundsX, boundsY) }
            .size(with(density) { DpSize(bounds.width.toDp(), bounds.height.toDp()) })
            .signingElementSemantics(
                selected = selected,
                labels = labels,
                // The page cell this frame lives in is the one whose aspect the session clamps by.
                reach = SigningElementsReducer.resizeReach(element, pageSizePx.width / pageSizePx.height),
                onSelect = { actions.onSelect(id) },
                onMove = { actions.onMove(id, it) },
                onResize = { actions.onResize(id, it) }
            )
            .signatureGrabGestures(
                frame = frame,
                ownership = page.ownership,
                placement = { currentPlacement },
                canResize = { currentSelected },
                metrics = metrics,
                onGrab = { actions.onSelect(id) },
                onPlacementChange = { actions.onPlace(id, it) }
            ),
        contentAlignment = Alignment.TopStart
    ) {
        if (selected) {
            DisposableEffect(id) { onDispose { page.selectionAnchor.clear(id) } }
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(imageX - boundsX, imageY - boundsY) }
                .size(
                    with(density) {
                        DpSize(zones.signature.width.toDp(), zones.signature.height.toDp())
                    }
                )
                // The selected element's toolbar sits outside the page's zoom and follows this,
                // every frame of a pan or a pinch.
                .then(
                    if (selected) {
                        Modifier.onLayoutRectChanged(throttleMillis = 0, debounceMillis = 0) {
                            page.selectionAnchor.report(id, it.boundsInRoot.toRect())
                        }
                    } else {
                        Modifier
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
        }
        if (selected) {
            SignatureSelectionFrame(
                zones = zones,
                // Page pixels to this box's own: the image box is laid out at its
                // truncated origin, so the frame follows the image, not the exact one.
                origin = Offset(
                    x = zones.signature.left - (imageX - boundsX),
                    y = zones.signature.top - (imageY - boundsY)
                ),
                scale = scale,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * The page an element frame lives on: its size in the overlay's (unzoomed) pixels, the
 * page's zoom around the overlay, the overlay's [SigningGestureOwnership], under which a
 * gesture the frame starts is its own, and the [SigningSelectionAnchor] the selected frame
 * reports its place on the screen to.
 */
internal class SigningPageContext(
    val sizePx: Size,
    val scale: Float,
    val ownership: SigningGestureOwnership,
    val selectionAnchor: SigningSelectionAnchor
)

/** What one element's frame reports back, each keyed by the element's id. */
internal class SigningElementActions(
    val onSelect: (Long) -> Unit,
    val onPlace: (Long, SignaturePlacement) -> Unit,
    val onMove: (Long, SignatureNudgeDirection) -> Unit,
    val onResize: (Long, ResizeFactor) -> Unit
)

/**
 * Screen-reader state plus the drag-free alternatives (WCAG 2.2 SC 2.5.7). The
 * description reads the current placement, so it re-announces as the element moves;
 * a double tap selects it, which brings up its handle. Grow and shrink take the bar's
 * step and are left out at the bound they would not pass, as the bar turns them off.
 */
private fun Modifier.signingElementSemantics(
    selected: Boolean,
    labels: SigningElementLabels,
    reach: ResizeReach,
    onSelect: () -> Unit,
    onMove: (SignatureNudgeDirection) -> Unit,
    onResize: (ResizeFactor) -> Unit
): Modifier = semantics(mergeDescendants = true) {
    contentDescription = labels.description
    this.selected = selected
    onClick(label = labels.select) { onSelect(); true }
    customActions = buildList {
        add(CustomAccessibilityAction(labels.moveUp) { onMove(SignatureNudgeDirection.Up); true })
        add(CustomAccessibilityAction(labels.moveDown) { onMove(SignatureNudgeDirection.Down); true })
        add(CustomAccessibilityAction(labels.moveLeft) { onMove(SignatureNudgeDirection.Left); true })
        add(CustomAccessibilityAction(labels.moveRight) { onMove(SignatureNudgeDirection.Right); true })
        if (reach.canGrow) add(CustomAccessibilityAction(labels.grow) { onResize(ResizeFactor.Grow); true })
        if (reach.canShrink) add(CustomAccessibilityAction(labels.shrink) { onResize(ResizeFactor.Shrink); true })
    }
}

/**
 * A selection frame around the image with a single knob beyond its bottom-end corner.
 * The knob is the only resize affordance, so no other corner is marked: a dot there
 * would suggest a handle that does not exist. Drawing only — where the frame and the
 * knob sit comes from [SignatureGrabPolicy], the same zones the touch areas come from.
 * [origin] is the page point at this canvas's top-left. The stroke and the corners are divided
 * by the page's [scale], so they look the same at any zoom, as the zones already do. The page is
 * light paper in both themes, so the sapphire and the white knob are too ([BeamSigningOnPaper]).
 */
@Composable
private fun SignatureSelectionFrame(
    zones: SignatureGrabZones,
    origin: Offset,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = SignatureFrameStyle.stroke.toPx() / scale
        val corner = CornerRadius(SignatureFrameStyle.corner.toPx() / scale)
        val selection = zones.selection
        drawRoundRect(
            color = BeamSigningOnPaper.frame,
            topLeft = Offset(selection.left, selection.top) - origin,
            size = Size(selection.width, selection.height),
            cornerRadius = corner,
            style = Stroke(width = strokeWidth)
        )
        val knob = zones.knob
        val center = Offset(knob.centerX, knob.centerY) - origin
        drawCircle(BeamSigningOnPaper.frame, knob.radius, center)
        drawCircle(BeamSigningOnPaper.knob, knob.radius - strokeWidth, center)
    }
}

/**
 * The frame's sizes on the screen. [metrics] turns them into page pixels at the page's
 * zoom for [SignatureGrabPolicy]; the stroke and the corner are only drawn.
 */
internal object SignatureFrameStyle {
    val stroke = 2.dp
    val corner = BeamUi.space6
    val padding = BeamUi.space4
    val knobRadius = 6.dp

    fun metrics(density: Float, scale: Float) = SignatureFrameMetrics(
        minTouchPx = BeamUi.minTouchTarget.value * density / scale,
        framePaddingPx = padding.value * density / scale,
        knobRadiusPx = knobRadius.value * density / scale
    )
}
