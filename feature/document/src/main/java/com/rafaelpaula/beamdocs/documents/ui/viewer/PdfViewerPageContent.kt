package com.rafaelpaula.beamdocs.documents.ui.viewer

import android.graphics.Bitmap
import android.print.PrintAttributes
import android.print.PrintManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.contract.ZoomableDocumentTransformBox
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberDocumentPageTransformState
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun PdfViewerPageItem(
    state: PdfViewerPageItemState,
    callbacks: PdfViewerPageItemCallbacks,
    config: PdfViewerPageItemConfig = PdfViewerPageItemConfig()
) {
    val pageIndex = state.pageIndex
    val slot = state.slot
    val thumbnailUri = state.thumbnailUri
    val rotationRequest = state.rotationRequest
    val showLoadingIndicator = config.showLoadingIndicator
    val onPageNeedsRender = callbacks.onPageNeedsRender
    val modifier = config.modifier
    val onRetryPage = callbacks.onRetryPage
    val pageInnerPadding = config.pageInnerPadding
    val showEmptyPageSurface = config.showEmptyPageSurface
    val onPageContentSettled = callbacks.onPageContentSettled
    val sharedModifier = config.sharedModifier
    val zoomEnabled = config.zoomEnabled
    val pageOverlay = config.pageOverlay
    val transformState = rememberDocumentPageTransformState(pageIndex)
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

    val showPageSurface = showEmptyPageSurface ||
        thumbnailUri != null ||
        slot is PdfViewerPageSlot.Ready ||
        slot is PdfViewerPageSlot.Error

    Surface(
        modifier = sharedModifier.then(modifier),
        color = if (showPageSurface) MaterialTheme.colorScheme.surface else Color.Transparent,
        shape = RoundedCornerShape(BeamRadius.md),
        tonalElevation = if (showPageSurface) 1.dp else 0.dp
    ) {
        ZoomableDocumentTransformBox(
            transformState = transformState,
            gesturesEnabled = zoomEnabled,
            modifier = Modifier
                .fillMaxSize()
                .padding(pageInnerPadding)
        ) {
            Crossfade(
                targetState = slot,
                animationSpec = tween(PdfPageContentCrossfadeMillis),
                label = "pdfPageContent"
            ) { renderedSlot ->
                when (renderedSlot) {
                    PdfViewerPageSlot.Empty,
                    PdfViewerPageSlot.Loading -> PdfViewerPlaceholder(
                        thumbnailUri = thumbnailUri,
                        showLoadingIndicator = showLoadingIndicator
                    )

                    is PdfViewerPageSlot.Error -> PdfViewerPageError(onRetryPage = onRetryPage)
                    is PdfViewerPageSlot.Ready -> PdfPageBitmap(
                        bitmap = renderedSlot.bitmap
                    )
                }
            }
            // Layered over the page bitmap, inside the transform box, so it shares
            // the page's coordinate space (fills the same rect as the Fit bitmap).
            pageOverlay(pageIndex)
        }
    }
}

internal data class PdfViewerPageItemState(
    val pageIndex: Int,
    val slot: PdfViewerPageSlot,
    val thumbnailUri: String?,
    val rotationRequest: Int
)

internal data class PdfViewerPageItemCallbacks(
    val onPageNeedsRender: (() -> Unit)?,
    val onRetryPage: (() -> Unit)? = null,
    val onPageContentSettled: (Int) -> Unit = {}
)

internal data class PdfViewerPageItemConfig(
    val modifier: Modifier = Modifier.fillMaxWidth().aspectRatio(DefaultPdfPageAspectRatio),
    val showLoadingIndicator: Boolean = true,
    val pageInnerPadding: Dp = BeamUi.space8,
    val showEmptyPageSurface: Boolean = true,
    val sharedModifier: Modifier = Modifier,
    val zoomEnabled: Boolean = true,
    val pageOverlay: @Composable BoxScope.(pageIndex: Int) -> Unit = {}
)

@Composable
private fun PdfPageBitmap(
    bitmap: Bitmap
) {
    androidx.compose.foundation.Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = stringResource(R.string.cd_document_thumbnail),
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun PdfViewerPlaceholder(
    thumbnailUri: String?,
    showLoadingIndicator: Boolean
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
                modifier = Modifier.fillMaxSize()
            )
            if (showLoadingIndicator) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(BeamUi.space12)
                        .size(BeamUi.iconLg)
                )
            }
        } else {
            if (!showLoadingIndicator) return@Box
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Icon(
                    imageVector = BeamIcons.PdfDocument,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.thumbnailDetail)
                )
                if (showLoadingIndicator) {
                    CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconLg))
                }
            }
        }
    }
}

@Composable
private fun PdfViewerPageError(
    onRetryPage: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.padding(BeamUi.space20),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = BeamIcons.PdfDocument,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = stringResource(R.string.pdf_viewer_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (onRetryPage != null) {
            TextButton(onClick = onRetryPage) {
                Text(stringResource(R.string.retry))
            }
        }
    }
}

@Composable
internal fun PdfViewerPageIndicator(
    visiblePage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val displayPage = visiblePage.coerceIn(0, safePageCount - 1) + 1
    val label = stringResource(
        R.string.pdf_viewer_page_indicator,
        displayPage,
        safePageCount
    )
    // The pill shows the short form because it is width-capped; a screen reader
    // has no such constraint and gets the sentence with the word "page" in it.
    val accessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator_a11y,
        displayPage,
        safePageCount
    )

    Surface(
        modifier = modifier
            .widthIn(max = PdfViewerPageIndicatorMaxWidth)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                traversalIndex = PdfViewerPageIndicatorTraversalIndex
            },
        shape = RoundedCornerShape(BeamRadius.pill),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = BeamElevation.floating,
        border = BorderStroke(BeamUi.borderHairline, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = BeamUi.space10,
                vertical = BeamUi.space4
            ),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun PdfViewerErrorContent() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(BeamUi.space20),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.pdf_viewer_error),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
