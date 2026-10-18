package com.rafaelpaula.beamdocs.signatures.ui


import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import kotlin.math.roundToInt

/**
 * Interactive layer for **in-place signing**, built to drop into the shared PDF
 * viewer's `pageOverlay` slot. It fills the page cell and treats that rect as the page
 * coordinate space (percent placement), so the same viewer that renders the document
 * also hosts the signature and the added elements — no second pager, no re-render, no
 * layout jump. Renders **only** the elements (the viewer owns the page bitmap and its
 * border), one [SigningElementFrame] each in stacking order, so the topmost takes a
 * touch first; this composable adds what is specific to the viewer cell: reporting its
 * aspect and tethering the selected element's handle bar.
 */
@Composable
internal fun SignatureOverlay(
    signatureBitmap: Bitmap?,
    elements: List<SigningElement>,
    selectedId: Long?,
    callbacks: SignatureOverlayCallbacks,
    modifier: Modifier = Modifier
) {
    val onPageAspectRatio = callbacks.onPageAspectRatio
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopStart
    ) {
        val density = LocalDensity.current
        val pageWidthPx = with(density) { maxWidth.toPx() }
        val pageHeightPx = with(density) { maxHeight.toPx() }
        if (pageWidthPx <= 0f || pageHeightPx <= 0f) return@BoxWithConstraints
        val pageSizePx = Size(pageWidthPx, pageHeightPx)

        // The displayed page cell is the placement's reference frame; report its
        // aspect so the nudge policy can clamp the elements vertically.
        LaunchedEffect(pageWidthPx, pageHeightPx) {
            onPageAspectRatio(pageWidthPx / pageHeightPx)
        }

        elements.forEach { element ->
            key(element.id) {
                SigningElementFrame(
                    element = element,
                    image = elementImage(element, signatureBitmap, callbacks.textPreview),
                    selected = element.id == selectedId,
                    pageSizePx = pageSizePx,
                    labels = signingElementLabels(element),
                    actions = callbacks.element
                )
            }
        }

        elements.firstOrNull { it.id == selectedId }?.let { selected ->
            val labels = signingElementLabels(selected)
            SignatureHandleBarSlot(
                pageSizePx = pageSizePx,
                placement = selected.placement
            ) {
                SigningHandleBar(
                    onResize = { callbacks.element.onResize(selected.id, it) },
                    growLabel = labels.grow,
                    shrinkLabel = labels.shrink,
                    textActions = handleActions(selected, callbacks)
                )
            }
        }
    }
}

/** What the overlay reports back: element edits, the page cell's aspect and the handle's actions. */
internal class SignatureOverlayCallbacks(
    val element: SigningElementActions,
    val onPageAspectRatio: (Float) -> Unit,
    val onChangeSignature: () -> Unit,
    val onEditElement: (Long) -> Unit,
    val onRemoveElement: (Long) -> Unit,
    val textPreview: suspend (String) -> Bitmap?
)

/** The signature draws its bitmap; text, dates and the check mark the save renderer's image. */
@Composable
private fun elementImage(
    element: SigningElement,
    signatureBitmap: Bitmap?,
    textPreview: suspend (String) -> Bitmap?
): Bitmap? = when (val content = element.content) {
    is StampContent.Signature -> signatureBitmap
    is StampContent.Text -> produceState<Bitmap?>(initialValue = null, content.text) {
        value = textPreview(content.text)
    }.value
}

/** Change for the signature, Edit and Remove for text and dates, Remove for a check mark. */
@Composable
private fun handleActions(
    element: SigningElement,
    callbacks: SignatureOverlayCallbacks
): List<SigningHandleAction> {
    val content = element.content
    if (content !is StampContent.Text) {
        return listOf(
            SigningHandleAction(
                label = stringResource(R.string.signature_change),
                description = stringResource(R.string.signature_change_description),
                onClick = callbacks.onChangeSignature
            )
        )
    }
    val remove = SigningHandleAction(
        label = stringResource(R.string.stamp_remove),
        description = stringResource(R.string.stamp_remove_description),
        onClick = { callbacks.onRemoveElement(element.id) }
    )
    if (content.kind == TextStampKind.Check) return listOf(remove)
    return listOf(
        SigningHandleAction(
            label = stringResource(R.string.stamp_edit),
            description = stringResource(R.string.stamp_edit_description),
            onClick = { callbacks.onEditElement(element.id) }
        ),
        remove
    )
}

/**
 * The handle bar hangs off the top-right corner of the selection frame, so it reads
 * as part of the selected object rather than as chrome floating over the document.
 * No flip-above/below: the only correction left is keeping it inside the page cell,
 * which matters at the top and left edges. The gap is measured from the handle's
 * touch area, so the visible pill sits its touch inset further from the element.
 */
@Composable
private fun SignatureHandleBarSlot(
    pageSizePx: Size,
    placement: SignaturePlacement,
    handle: @Composable () -> Unit
) {
    val density = LocalDensity.current
    var handleSize by remember { mutableStateOf(IntSize.Zero) }
    val elementWidth = pageSizePx.width * placement.widthPercent
    val x = (pageSizePx.width * placement.xPercent).toInt()
    val y = (pageSizePx.height * placement.yPercent).toInt()
    val gapPx = with(density) { BeamUi.space8.toPx() }
    val handleW = handleSize.width.toFloat()
    val handleH = handleSize.height.toFloat()
    val handleX = (x + elementWidth - handleW)
        .coerceIn(0f, (pageSizePx.width - handleW).coerceAtLeast(0f))
    val handleY = (y - gapPx - handleH)
        .coerceIn(0f, (pageSizePx.height - handleH).coerceAtLeast(0f))
    Box(
        modifier = Modifier
            .offset { IntOffset(handleX.roundToInt(), handleY.roundToInt()) }
            .onSizeChanged { handleSize = it }
    ) {
        handle()
    }
}
