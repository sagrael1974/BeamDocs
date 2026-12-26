package com.rafaelpaula.beamdocs.pdf.ui.viewer

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil3.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.callback.noOp1
import com.rafaelpaula.beamdocs.core.ui.callback.noOp2
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageTransformState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageZoomGestures
import com.rafaelpaula.beamdocs.documents.ui.contract.NeverKeepScreenSize
import com.rafaelpaula.beamdocs.documents.ui.contract.NoPageFocus
import com.rafaelpaula.beamdocs.documents.ui.contract.ZoomableDocumentTransformBox
import com.rafaelpaula.beamdocs.documents.ui.contract.documentPageWindow
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberDocumentPageTransformState
import kotlinx.coroutines.delay

@Composable
internal fun PdfViewerPageItem(
    state: PdfViewerPageItemState,
    callbacks: PdfViewerPageItemCallbacks,
    config: PdfViewerPageItemConfig = PdfViewerPageItemConfig()
) {
    val pageIndex = state.pageIndex
    val slot = state.slot
    val rotationRequest = state.rotationRequest
    val onPageNeedsRender = callbacks.onPageNeedsRender
    val modifier = config.modifier
    val onRetryPage = callbacks.onRetryPage
    val onPageContentSettled = callbacks.onPageContentSettled
    val zoom = config.zoom
    val pageOverlay = config.pageOverlay
    val transformState = rememberDocumentPageTransformState(pageIndex)
    // The workspace locks paging while any page is drawn larger than it fits, zoomed or
    // compensated, so a pan is never also a swipe.
    val onZoomedChanged = callbacks.onZoomedChanged
    val onTransformStateChanged = callbacks.onTransformStateChanged
    LaunchedEffect(transformState, pageIndex) {
        snapshotFlow { transformState.canPan }.collect { onZoomedChanged(pageIndex, it) }
    }
    DisposableEffect(transformState, pageIndex) {
        onTransformStateChanged(pageIndex, transformState)
        onDispose {
            onZoomedChanged(pageIndex, false)
            onTransformStateChanged(pageIndex, null)
        }
    }
    LaunchedEffect(rotationRequest) {
        if (rotationRequest > 0) {
            transformState.rotateClockwise()
        }
    }
    LaunchedEffect(pageIndex, slot) {
        if (slot is PdfViewerPageSlot.Empty) {
            onPageNeedsRender?.invoke()
        }
    }
    LaunchedEffect(pageIndex, slot) {
        if (slot is PdfViewerPageSlot.Ready) {
            delay(PdfPageContentCrossfadeMillis.toLong())
            onPageContentSettled(pageIndex)
        }
    }

    // The window clips; the paper lies inside the zoom. They are one rect unless the page is
    // compensated, when the window keeps the tray's width and the tray may show beside the paper.
    // The frame around the window is unclipped, so the board's shadow and peek can lie outside it.
    val description = state.description
    Box(
        modifier = modifier
            .documentPageWindow(DefaultPdfPageAspectRatio, fillWhile = config.keepScreenSize)
            // Merged, so TalkBack stops on the page once and hears the counter with it; a retry
            // button stays its own stop.
            .then(if (description != null) Modifier.semantics(mergeDescendants = true) { contentDescription = description } else Modifier)
    ) {
        state.peek?.let { PdfViewerPagePeekLayer(it, config.appearance) }
        Box(
            modifier = Modifier
                .matchParentSize()
                .pageShadow(config.appearance, transformState, config.keepScreenSize)
                .clip(config.appearance.pageShape)
        ) {
            ZoomableDocumentTransformBox(
                transformState = transformState,
                contentAspectRatio = DefaultPdfPageAspectRatio,
                gestures = zoom,
                keepScreenSize = config.keepScreenSize,
                focus = config.focus,
                modifier = Modifier.fillMaxSize()
            ) {
                PdfPagePaper(config.appearance, transformState) {
                    PdfPageContent(state, onRetryPage, pdfPageLook(config.appearance), config.appearance)
                    // Layered over the page bitmap on the paper, so it shares the page's coordinate
                    // space (fills the same rect as the Fit bitmap); the scale it is drawn at is
                    // passed along for what must keep its size on screen.
                    pageOverlay(pageIndex, transformState.effectiveScale)
                }
            }
        }
    }
}

@Composable
private fun pdfPageLook(appearance: PdfWorkspaceAppearance): PdfPageLook {
    val ink = pdfPagePaperInk(appearance)
    return PdfPageLook(pdfPageColorFilter(appearance), ink, ownInk = ink != BeamColors.current)
}

@Composable
private fun PdfPagePaper(
    appearance: PdfWorkspaceAppearance,
    page: DocumentPageTransformState,
    content: @Composable BoxScope.() -> Unit
) {
    val typing by remember(page) { derivedStateOf { page.scale != page.effectiveScale } }
    val ownCorners = typing && appearance.isBoardFrame
    Surface(
        modifier = Modifier.fillMaxSize().then(if (ownCorners) Modifier.paperCornersWhileTyping(page) else Modifier),
        color = pdfPageSurfaceColor(appearance),
        contentColor = pdfPagePaperInk(appearance).text,
        shape = if (ownCorners) RectangleShape else appearance.pageShape
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
    }
}

@Composable
private fun PdfPageContent(
    state: PdfViewerPageItemState,
    onRetryPage: (() -> Unit)?,
    look: PdfPageLook,
    appearance: PdfWorkspaceAppearance
) {
    val thumbnailUri = state.thumbnailUri
    // The new content fades in over the old one, which stays opaque until it is covered:
    // two half-transparent pages let the sheet under them through, a dip measured on
    // device as the thumbnail gave way to the render (2026-10-09).
    AnimatedContent(
        targetState = state.slot.crossfadeTarget(),
        transitionSpec = {
            fadeIn(tween(PdfPageContentCrossfadeMillis)) togetherWith
                fadeOut(snap(PdfPageContentCrossfadeMillis)) using null
        },
        label = "pdfPageContent"
    ) { renderedSlot ->
        when (renderedSlot) {
            PdfViewerPageSlot.Empty,
            PdfViewerPageSlot.Loading -> PdfViewerPlaceholder(thumbnailUri = thumbnailUri, look = look)

            is PdfViewerPageSlot.Error -> if (appearance.showsBoardPageError) {
                PdfViewerBoardPageError(messageRes = renderedSlot.error.toMessageRes(), onRetry = onRetryPage)
            } else {
                PdfViewerErrorCard(messageRes = renderedSlot.error.toMessageRes(), onRetry = onRetryPage)
            }

            is PdfViewerPageSlot.Ready -> PdfPageBitmap(
                bitmap = renderedSlot.bitmap,
                colorFilter = look.colorFilter
            )
        }
    }
}

/**
 * Empty and Loading draw the same placeholder, so a page that starts loading keeps it: as two
 * contents they crossfaded to a second placeholder that had to load the thumbnail again, and the
 * page faded towards an empty sheet meanwhile (measured 2026-10-09).
 */
private fun PdfViewerPageSlot.crossfadeTarget(): PdfViewerPageSlot =
    if (this == PdfViewerPageSlot.Empty) PdfViewerPageSlot.Loading else this

/**
 * How the page's content is laid on the paper: the render's tone and the placeholder's ink. [ownInk]
 * is false where the ink is the theme's own, so the spinner keeps its default colour there.
 */
private data class PdfPageLook(val colorFilter: ColorFilter?, val ink: BeamPalette, val ownInk: Boolean)

internal data class PdfViewerPageItemState(
    val pageIndex: Int,
    val slot: PdfViewerPageSlot,
    val thumbnailUri: String?,
    val rotationRequest: Int,
    /** The spoken counter, on the page itself where the board shows no counter (one page). */
    val description: String? = null,
    /** The next page peeking beside this one (the PostScan board only). */
    val peek: PdfViewerPagePeek? = null
)

internal data class PdfViewerPageItemCallbacks(
    val onPageNeedsRender: (() -> Unit)?,
    val onRetryPage: (() -> Unit)? = null,
    val onPageContentSettled: (Int) -> Unit = noOp1(),
    val onZoomedChanged: (pageIndex: Int, zoomed: Boolean) -> Unit = noOp2(),
    /** The page's zoom, while the page is composed; null once it leaves. */
    val onTransformStateChanged: (pageIndex: Int, state: DocumentPageTransformState?) -> Unit = noOp2()
)

internal data class PdfViewerPageItemConfig(
    /** Around the page's window, which fits the page into whatever room this leaves it. */
    val modifier: Modifier = Modifier,
    val zoom: DocumentPageZoomGestures = DocumentPageZoomGestures.PinchAndDoubleTap,
    val pageOverlay: @Composable BoxScope.(pageIndex: Int, scale: Float) -> Unit = NoPageOverlay,
    val keepScreenSize: () -> Boolean = NeverKeepScreenSize,
    val focus: () -> Rect? = NoPageFocus,
    val appearance: PdfWorkspaceAppearance = PdfWorkspaceAppearance.Standard
)

@Composable
private fun PdfPageBitmap(
    bitmap: Bitmap,
    colorFilter: ColorFilter?
) {
    androidx.compose.foundation.Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = stringResource(R.string.cd_document_thumbnail),
        contentScale = ContentScale.Fit,
        colorFilter = colorFilter,
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * One loading treatment: the thumbnail stands in for the page when there is one,
 * and it is its own progress signal - stacking a spinner on top of a picture of
 * the page says nothing the picture does not. Only a page with nothing to show
 * yet gets the icon and the spinner.
 */
@Composable
private fun PdfViewerPlaceholder(
    thumbnailUri: String?,
    look: PdfPageLook
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnailUri != null) {
            AsyncImage(
                model = thumbnailUri,
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.Fit,
                // The thumbnail takes the render's tone, so the render does not dim it on arrival.
                colorFilter = look.colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Icon(
                    imageVector = BeamIcons.PdfDocument,
                    contentDescription = null,
                    tint = look.ink.textSub,
                    modifier = Modifier.size(BeamUi.thumbnailDetail)
                )
                CircularProgressIndicator(
                    modifier = Modifier.size(BeamUi.iconLg),
                    color = if (look.ownInk) look.ink.primary else ProgressIndicatorDefaults.circularColor
                )
            }
        }
    }
}
