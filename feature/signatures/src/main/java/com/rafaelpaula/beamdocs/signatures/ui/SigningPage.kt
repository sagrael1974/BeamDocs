package com.rafaelpaula.beamdocs.signatures.ui


import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R

@Composable
internal fun SigningPage(
    session: SignDocumentSession,
    pageIndex: Int,
    renderPage: suspend (Int) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val isCurrent = pageIndex == session.state.currentPageIndex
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
        if (isCurrent) session.onPageAspectRatio(aspectRatio)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val pageSizePx = fitPageSize(
            availableWidthPx = maxWidthPx,
            availableHeightPx = maxHeightPx,
            aspectRatio = aspectRatio
        )
        val pageSizeDp = with(density) {
            DpSize(pageSizePx.width.toDp(), pageSizePx.height.toDp())
        }

        // The document is fixed (no zoom/pan): it fits the viewport and only the
        // signature is interactive — drag to move, pinch or corner handles to scale.
        Box(
            modifier = Modifier
                .size(pageSizeDp)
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

            val signatureBitmap = session.state.signaturePreview
            if (isCurrent && signatureBitmap != null) {
                SignaturePlacementFrame(
                    signatureBitmap = signatureBitmap,
                    placement = session.state.currentPlacement,
                    pageIndex = pageIndex,
                    pageSizePx = pageSizePx,
                    onPlacementChange = session.onPlacementChange,
                    onMoveSignature = session.onMoveSignature,
                    onResizeSignature = session.onResizeSignature
                )
            }
        }
    }
}

/** Largest [aspectRatio] rectangle that fits the available space, never below 1px. */
private fun fitPageSize(
    availableWidthPx: Float,
    availableHeightPx: Float,
    aspectRatio: Float
): Size {
    val width = if (availableWidthPx / aspectRatio <= availableHeightPx) {
        availableWidthPx
    } else {
        availableHeightPx * aspectRatio
    }.coerceAtLeast(1f)
    return Size(width, (width / aspectRatio).coerceAtLeast(1f))
}
