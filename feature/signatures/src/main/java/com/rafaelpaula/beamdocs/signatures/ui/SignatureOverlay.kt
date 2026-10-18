package com.rafaelpaula.beamdocs.signatures.ui


import android.graphics.Bitmap
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent

/**
 * Interactive layer for **in-place signing**, built to drop into the shared PDF
 * viewer's `pageOverlay` slot. It fills the page cell and treats that rect as the page
 * coordinate space (percent placement), so the same viewer that renders the document
 * also hosts the signature and the added elements — no second pager, no re-render, no
 * layout jump. Renders **only** the elements (the viewer owns the page bitmap and its
 * border), one [SigningElementFrame] each in stacking order, so the topmost takes a
 * touch first. The selected element's actions are in the context row under the page,
 * not over the document text.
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
    }
}

/** What the overlay reports back: element edits and the page cell's aspect. */
internal class SignatureOverlayCallbacks(
    val element: SigningElementActions,
    val onPageAspectRatio: (Float) -> Unit,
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
