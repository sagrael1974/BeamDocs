package com.rafaelpaula.beamdocs.signatures.ui


import android.graphics.Bitmap
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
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

        // Under the elements, so each element still takes its own touches first. Only a tap
        // reaches it - a swipe still pages the viewer.
        SigningPageTapLayer(
            pageSizePx = pageSizePx,
            armedPrompt = callbacks.armedPrompt,
            onPageTap = callbacks.onPageTap
        )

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

/**
 * What the overlay reports back: element edits, the page cell's aspect and taps on the page
 * outside the elements. [armedPrompt] is what the page says while a tool is armed.
 */
internal class SignatureOverlayCallbacks(
    val element: SigningElementActions,
    val onPageAspectRatio: (Float) -> Unit,
    val onPageTap: (PagePoint) -> Unit,
    val armedPrompt: String?,
    val textPreview: suspend (String) -> Bitmap?
)

/**
 * The page outside the elements: a tap reports where it landed, as fractions of the page.
 * While a tool is armed the page is a button for TalkBack too, saying where to tap and
 * offering to add in the middle of the page, so the tap is never the only way in.
 */
@Composable
private fun SigningPageTapLayer(
    pageSizePx: Size,
    armedPrompt: String?,
    onPageTap: (PagePoint) -> Unit
) {
    val currentOnPageTap by rememberUpdatedState(onPageTap)
    val placeInMiddle = stringResource(R.string.fill_sign_place_in_middle)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag(SigningPageTapLayerTag)
            .pointerInput(pageSizePx) {
                detectTapGestures { offset ->
                    currentOnPageTap(PagePoint(offset.x / pageSizePx.width, offset.y / pageSizePx.height))
                }
            }
            .then(
                if (armedPrompt != null) {
                    Modifier.semantics {
                        contentDescription = armedPrompt
                        role = Role.Button
                        onClick(label = placeInMiddle) {
                            currentOnPageTap(PagePoint(0.5f, 0.5f))
                            true
                        }
                    }
                } else {
                    Modifier
                }
            )
    )
}

internal const val SigningPageTapLayerTag = "signing_page_tap_layer"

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
