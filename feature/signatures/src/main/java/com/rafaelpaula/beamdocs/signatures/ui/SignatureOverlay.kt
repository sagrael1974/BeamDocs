package com.rafaelpaula.beamdocs.signatures.ui


import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import kotlin.math.roundToInt

/**
 * Interactive signature layer for **in-place signing**, built to drop into the
 * shared PDF viewer's `pageOverlay` slot. It fills the page cell and treats that
 * rect as the page coordinate space (percent placement), so the same viewer that
 * renders the document also hosts the signature — no second pager, no re-render,
 * no layout jump. Renders **only** the signature (the viewer owns the page bitmap
 * and its border). The signature itself, its gestures and its non-drag alternatives
 * come from the shared [SignaturePlacementFrame]; this composable adds what is
 * specific to the viewer cell: reporting its aspect and tethering the handle bar.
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

        SignaturePlacementFrame(
            signatureBitmap = signatureBitmap,
            placement = placement,
            pageIndex = pageIndex,
            pageSizePx = Size(pageWidthPx, pageHeightPx),
            onPlacementChange = onPlacementChange,
            onMoveSignature = onMoveSignature,
            onResizeSignature = onResizeSignature
        )

        SignatureHandleBarSlot(
            pageSizePx = Size(pageWidthPx, pageHeightPx),
            placement = placement,
            onResizeSignature = onResizeSignature
        )
    }
}

/**
 * The handle bar hangs off the top-right corner of the selection frame, so it reads
 * as part of the selected object rather than as chrome floating over the document.
 * No flip-above/below: the only correction left is keeping it inside the page cell,
 * which matters at the top and left edges.
 */
@Composable
private fun SignatureHandleBarSlot(
    pageSizePx: Size,
    placement: SignaturePlacement,
    onResizeSignature: (Float) -> Unit
) {
    val density = LocalDensity.current
    var handleSize by remember { mutableStateOf(IntSize.Zero) }
    val signatureWidth = pageSizePx.width * placement.widthPercent
    val x = (pageSizePx.width * placement.xPercent).toInt()
    val y = (pageSizePx.height * placement.yPercent).toInt()
    val gapPx = with(density) { BeamUi.space8.toPx() }
    val handleW = handleSize.width.toFloat()
    val handleH = handleSize.height.toFloat()
    val handleX = (x + signatureWidth - handleW)
        .coerceIn(0f, (pageSizePx.width - handleW).coerceAtLeast(0f))
    val handleY = (y - gapPx - handleH)
        .coerceIn(0f, (pageSizePx.height - handleH).coerceAtLeast(0f))
    Box(
        modifier = Modifier
            .offset { IntOffset(handleX.roundToInt(), handleY.roundToInt()) }
            .onSizeChanged { handleSize = it }
    ) {
        SignatureHandleBar(onResize = onResizeSignature)
    }
}
