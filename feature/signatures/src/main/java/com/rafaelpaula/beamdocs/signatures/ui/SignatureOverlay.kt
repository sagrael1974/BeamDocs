package com.rafaelpaula.beamdocs.signatures.ui


import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent

/**
 * Interactive layer for **in-place signing**, built to drop into the shared PDF
 * viewer's `pageOverlay` slot. It fills the page cell and treats that rect as the page
 * coordinate space (percent placement), so the same viewer that renders the document
 * also hosts the signature and the added elements — no second pager, no re-render, no
 * layout jump. Renders **only** the elements (the viewer owns the page bitmap and its
 * border), one [SigningElementFrame] each in stacking order, so the topmost takes a
 * touch first. The selected element's actions are in [SigningSelectionToolbar], over the
 * page next to the element, which [selectionAnchor] tells where it is. Who owns a gesture - an element or the page - is decided
 * at its first down ([SigningGestureOwnership]). [scale] is the page's zoom around the
 * overlay; what must keep its size on screen divides by it.
 */
@Composable
internal fun SignatureOverlay(
    scale: Float,
    signatureBitmap: Bitmap?,
    elements: List<SigningElement>,
    selectedId: Long?,
    selectionAnchor: SigningSelectionAnchor,
    callbacks: SignatureOverlayCallbacks,
    modifier: Modifier = Modifier
) {
    val onPageAspectRatio = callbacks.onPageAspectRatio
    val currentOnPageTap by rememberUpdatedState(callbacks.onPageTap)
    val ownership = remember { SigningGestureOwnership() }
    val currentScale by rememberUpdatedState(scale)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .signingPageGestures(ownership, scale = { currentScale }) { point -> currentOnPageTap(point) },
        contentAlignment = Alignment.TopStart
    ) {
        val density = LocalDensity.current
        val pageWidthPx = with(density) { maxWidth.toPx() }
        val pageHeightPx = with(density) { maxHeight.toPx() }
        if (pageWidthPx <= 0f || pageHeightPx <= 0f) return@BoxWithConstraints
        val pageSizePx = Size(pageWidthPx, pageHeightPx)
        val page = SigningPageContext(
            sizePx = pageSizePx,
            scale = scale,
            ownership = ownership,
            selectionAnchor = selectionAnchor
        )

        // The displayed page cell is the placement's reference frame; report its
        // aspect so the nudge policy can clamp the elements vertically.
        LaunchedEffect(pageWidthPx, pageHeightPx) {
            onPageAspectRatio(pageWidthPx / pageHeightPx)
        }

        // Under the elements: what TalkBack finds on the page between them.
        SigningPageTapLayer(
            armedPrompt = callbacks.armedPrompt,
            onPageTap = callbacks.onPageTap
        )

        // Compose grows a pointer target smaller than the platform minimum to that minimum,
        // in the target's own, unzoomed pixels: at 3x a frame would answer across three
        // times 48 dp on screen. The frames size their targets themselves. Remembered: a
        // new configuration restarts every frame's pointer input, which used to cut a
        // resize off after its first steps, because each step recomposes the overlay.
        val platformConfiguration = LocalViewConfiguration.current
        val zoomedConfiguration = remember(platformConfiguration, scale) {
            ZoomedViewConfiguration(platformConfiguration, scale)
        }
        CompositionLocalProvider(LocalViewConfiguration provides zoomedConfiguration) {
            elements.forEach { element ->
                key(element.id) {
                    SigningElementFrame(
                        element = element,
                        image = elementImage(element, signatureBitmap, callbacks.textPreview),
                        selected = element.id == selectedId,
                        page = page,
                        labels = signingElementLabels(element),
                        actions = callbacks.element
                    )
                }
            }
        }
    }
}

/**
 * The platform's view configuration with the minimum touch target measured on screen: the
 * elements sit inside the page's zoom, [scale], so the minimum in their own pixels is
 * divided by it. Everything else, the touch slop included, is the platform's.
 */
private class ZoomedViewConfiguration(
    private val platform: ViewConfiguration,
    private val scale: Float
) : ViewConfiguration by platform {
    override val minimumTouchTargetSize: DpSize
        get() = platform.minimumTouchTargetSize / scale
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
 * The page outside the elements. A touch here is the page's: the overlay's
 * [signingPageGestures] reports a tap where it landed, as fractions of the page, and
 * leaves a pinch or a pan to the zoomable page. While a tool is armed the page is a
 * button for TalkBack too, saying where to tap and offering to add in the middle of the
 * page, so the tap is never the only way in.
 */
@Composable
private fun SigningPageTapLayer(
    armedPrompt: String?,
    onPageTap: (PagePoint) -> Unit
) {
    val currentOnPageTap by rememberUpdatedState(onPageTap)
    val placeInMiddle = stringResource(R.string.fill_sign_place_in_middle)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag(SigningPageTapLayerTag)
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
