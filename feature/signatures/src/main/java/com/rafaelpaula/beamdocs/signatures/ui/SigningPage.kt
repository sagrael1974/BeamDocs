package com.rafaelpaula.beamdocs.signatures.ui


import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun SigningPage(
    pageIndex: Int,
    isCurrent: Boolean,
    signatureBitmap: Bitmap?,
    placement: SignaturePlacement,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    onPageAspectRatio: (Float) -> Unit,
    renderPage: suspend (Int) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val pageBitmap by produceState<Bitmap?>(initialValue = null, pageIndex) {
        value = renderPage(pageIndex)
    }

    val bitmap = pageBitmap
    if (bitmap == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val aspectRatio = bitmap.width.toFloat() / bitmap.height.toFloat()

    // Report the current page's real aspect ratio so the sheet's precise controls can
    // clamp the signature vertically without owning the page bitmap.
    LaunchedEffect(isCurrent, aspectRatio) {
        if (isCurrent) onPageAspectRatio(aspectRatio)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val pageWidthPx = if (maxWidthPx / aspectRatio <= maxHeightPx) {
            maxWidthPx
        } else {
            maxHeightPx * aspectRatio
        }.coerceAtLeast(1f)
        val pageHeightPx = (pageWidthPx / aspectRatio).coerceAtLeast(1f)
        val pageWidthDp = with(density) { pageWidthPx.toDp() }
        val pageHeightDp = with(density) { pageHeightPx.toDp() }

        // The document is fixed (no zoom/pan): it fits the viewport and only the
        // signature is interactive — drag to move, pinch or corner handles to scale.
        Box(
            modifier = Modifier
                .size(pageWidthDp, pageHeightDp)
                .clip(RoundedCornerShape(BeamRadius.sm))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    BeamUi.borderThin,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(BeamRadius.sm)
                ),
            contentAlignment = Alignment.TopStart
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            if (isCurrent && signatureBitmap != null) {
                val currentPlacement by rememberUpdatedState(placement)
                val signatureWidth = pageWidthPx * placement.widthPercent
                val signatureHeight = signatureWidth / signatureBitmap.width * signatureBitmap.height
                val x = (pageWidthPx * placement.xPercent).toInt()
                val y = (pageHeightPx * placement.yPercent).toInt()
                val signatureAspectRatio = signatureBitmap.width.toFloat() / signatureBitmap.height.toFloat()

                // Screen-reader state + drag-free alternatives (WCAG 2.2 SC 2.5.7).
                // These read the current placement, so they re-announce as it changes.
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
                        // Touch/hit rectangle equals the graphic rectangle the clamp uses,
                        // so the two stay in sync (fixes the sizeIn-vs-clamp mismatch). The
                        // 48dp corner handles and the a11y actions cover small signatures.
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
                            detectTransformGestures(
                                panZoomLock = true
                            ) { _, pan, zoom, _ ->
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
            }
        }
    }
}
