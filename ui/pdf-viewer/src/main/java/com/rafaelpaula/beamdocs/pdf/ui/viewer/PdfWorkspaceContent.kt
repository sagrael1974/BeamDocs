package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import com.rafaelpaula.beamdocs.core.ui.callback.noOp1
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageTransformState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageZoomGestures
import com.rafaelpaula.beamdocs.documents.ui.contract.NeverKeepScreenSize
import com.rafaelpaula.beamdocs.documents.ui.contract.NoPageFocus
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The space a host gives the preview, with a tray in it that is only as tall as a page.
 *
 * The host decides how much room there is and where its own chrome sits; [pdfWorkspaceTrayHeight]
 * decides how much of that room the tray uses, and the leftover stays the host's background rather
 * than becoming painted tray. Anything anchored to the tray - a signing affordance, a page hint -
 * belongs inside this box, so it follows the tray instead of the budget.
 */
@Composable
fun PdfWorkspaceTrayBox(
    pageLayout: PdfWorkspacePageLayout,
    modifier: Modifier = Modifier,
    /** The same value the host passes in [PdfWorkspaceConfig.appearance]: its insets size the tray. */
    appearance: PdfWorkspaceAppearance = PdfWorkspaceAppearance.Standard,
    content: @Composable BoxScope.() -> Unit
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = appearance.trayAlignment) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(
                    pdfWorkspaceTrayHeight(
                        availableWidth = maxWidth,
                        availableHeight = maxHeight,
                        pageLayout = pageLayout,
                        appearance = appearance
                    )
                ),
            content = content
        )
    }
}

@Composable
fun PdfWorkspaceContent(
    uiState: PdfViewerUiState,
    callbacks: PdfWorkspaceCallbacks,
    modifier: Modifier = Modifier,
    config: PdfWorkspaceConfig = PdfWorkspaceConfig()
) {
    val density = LocalDensity.current
    val renderWidth = remember { PdfWorkspaceRenderWidth() }
    BoxWithConstraints(
        modifier = modifier
            // The frame is the module's, not the host's. Two hosts each picking a radius is how the
            // same surface came to read as two components.
            .clip(RoundedCornerShape(config.appearance.trayCornerRadius))
            .background(pdfWorkspaceTrayColor(config.appearance))
            .semantics {
                isTraversalGroup = true
                traversalIndex = PdfWorkspaceTraversalIndex
            }
    ) {
        // The flag is read with the tray's size, not on its own: when it flips first, a
        // recomposition would still see the narrowed tray and take that width as the rest.
        val targetWidthPx = renderWidth.targetWidthPx(
            measuredWidthPx = with(density) {
                pdfWorkspaceTargetWidthPx(
                    pageLayout = config.pageLayout,
                    availableWidthPx = maxWidth.toPx().toInt(),
                    availableHeightPx = maxHeight.toPx().toInt(),
                    pagePaddingPx = config.appearance.pagePaddingPx(this)
                )
            },
            keepsScreenSize = Snapshot.withoutReadObservation { config.keepPageScreenSize() }
        )
        // Pages report their zoom here; while any is zoomed the user cannot page, so a pan
        // that reaches the page's edge, or a pinch back to 1x, never also turns the page.
        val zoomedPages = remember { mutableStateMapOf<Int, Boolean>() }
        // The zoom of each composed page, for the Fit pill: it resets the page the user sees.
        val pageTransforms = remember { mutableStateMapOf<Int, DocumentPageTransformState>() }
        val model = PdfWorkspaceRenderModel(
            uiState = uiState,
            callbacks = callbacks,
            config = config,
            zoomedPages = zoomedPages,
            pageTransforms = pageTransforms,
            targetWidthPx = targetWidthPx,
            pageIndexes = remember(uiState.pageCount) {
                if (uiState.pageCount > 0) (0 until uiState.pageCount).toList() else listOf(0)
            },
            singlePageDescription = if (config.appearance == PdfWorkspaceAppearance.PostScanBoard && uiState.pageCount == 1) {
                pdfViewerPageDescription(visiblePage = 0, pageCount = 1)
            } else {
                null
            }
        )
        val viewerError = uiState.viewerError
        when {
            viewerError != null -> PdfWorkspaceSessionError(viewerError, config.appearance)
            config.pageLayout == PdfWorkspacePageLayout.Horizontal -> PdfHorizontalWorkspace(model)
            else -> PdfVerticalWorkspace(model)
        }
        PdfWorkspaceChrome(uiState = uiState, config = config, pageTransforms = pageTransforms, trayWidth = maxWidth, trayHeight = maxHeight)
    }
}

@Composable
private fun PdfHorizontalWorkspace(model: PdfWorkspaceRenderModel) {
    // For a host whose page is already known at the first composition - the handover curtain,
    // which is a still and never opens anything. Starting at zero and scrolling would show page
    // one for a frame, which is the jump the curtain exists to prevent.
    //
    // It is read once, so it is *not* how a page arrives later: a host that opens a file
    // asynchronously has to send a `pageScrollRequest`, which also suppresses the report below
    // until the pager has moved.
    val pagerState = rememberPagerState(
        initialPage = model.uiState.visiblePage.coerceIn(0, (model.uiState.pageCount - 1).coerceAtLeast(0)),
        pageCount = { model.uiState.pageCount.coerceAtLeast(1) }
    )
    var handledRequestId by remember { mutableStateOf<Long?>(null) }
    val request = model.uiState.pageScrollRequest
    val hasPendingRequest = request != null && handledRequestId != request.id && model.uiState.pageCount > 0

    LaunchedEffect(pagerState, request?.id, model.uiState.pageCount) {
        if (request != null && model.uiState.pageCount > 0 && handledRequestId != request.id) {
            pagerState.scrollToPage(request.pageIndex.coerceIn(0, model.uiState.pageCount - 1))
            handledRequestId = request.id
        }
    }
    LaunchedEffect(pagerState, model.uiState.pageCount, model.targetWidthPx, request?.id, handledRequestId) {
        if (!hasPendingRequest) snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { model.callbacks.onVisiblePageChanged(it, model.targetWidthPx) }
    }
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        // A host with no session behind it has exactly one page it can show. Letting the user swipe
        // to the others would offer pages that can never render, because there is nothing to
        // render them with.
        userScrollEnabled = model.userScrollEnabled,
        pageSpacing = PdfWorkspaceMetrics.pageSpacing
    ) { pageIndex ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(model.config.appearance.pagePadding()),
            contentAlignment = Alignment.Center
        ) {
            PdfViewerPageItem(
                // A zoomed page locks paging, so it offers no next page meanwhile.
                state = model.pageItemState(
                    pageIndex,
                    peekVisibility = { if (model.userScrollEnabled) pagerState.peekVisibility(pageIndex) else 0f }
                ),
                callbacks = model.pageItemCallbacks(pageIndex),
                config = model.pageItemConfig()
            )
        }
    }
}

@Composable
private fun PdfVerticalWorkspace(model: PdfWorkspaceRenderModel) {
    val listState = rememberLazyListState()
    var handledRequestId by remember { mutableStateOf<Long?>(null) }
    val request = model.uiState.pageScrollRequest
    val hasPendingRequest = request != null && handledRequestId != request.id && model.uiState.pageCount > 0

    LaunchedEffect(listState, request?.id, model.uiState.pageCount) {
        if (request != null && model.uiState.pageCount > 0 && handledRequestId != request.id) {
            listState.scrollToItem(request.pageIndex.coerceIn(0, model.uiState.pageCount - 1))
            handledRequestId = request.id
        }
    }
    LaunchedEffect(listState, model.uiState.pageCount, model.targetWidthPx, request?.id, handledRequestId) {
        if (!hasPendingRequest) snapshotFlow { listState.centerVisibleItemIndex() }
            .distinctUntilChanged()
            .collect { model.callbacks.onVisiblePageChanged(it, model.targetWidthPx) }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = model.userScrollEnabled,
        contentPadding = model.config.appearance.pagePadding(),
        verticalArrangement = Arrangement.spacedBy(PdfWorkspaceMetrics.pageSpacing)
    ) {
        items(model.pageIndexes, key = { "pdf-page-$it" }) { pageIndex ->
            PdfViewerPageItem(
                state = model.pageItemState(pageIndex),
                callbacks = model.pageItemCallbacks(pageIndex),
                config = model.pageItemConfig()
            )
        }
    }
}

private data class PdfWorkspaceRenderModel(
    val uiState: PdfViewerUiState,
    val callbacks: PdfWorkspaceCallbacks,
    val config: PdfWorkspaceConfig,
    val targetWidthPx: Int,
    val pageIndexes: List<Int>,
    val zoomedPages: MutableMap<Int, Boolean>,
    val pageTransforms: MutableMap<Int, DocumentPageTransformState>,
    val singlePageDescription: String?
) {
    val userScrollEnabled: Boolean
        get() = config.pagingEnabled && zoomedPages.values.none { it }

    /** [peekVisibility] comes from the pager; the board peeks only where the user can page on. */
    fun pageItemState(pageIndex: Int, peekVisibility: (() -> Float)? = null) = PdfViewerPageItemState(
        pageIndex = pageIndex,
        slot = if (uiState.pageCount == 0) PdfViewerPageSlot.Loading else uiState.slots[pageIndex] ?: PdfViewerPageSlot.Empty,
        thumbnailUri = uiState.thumbnailUri.takeIf { pageIndex == 0 },
        rotationRequest = config.rotationRequests[pageIndex] ?: 0,
        description = singlePageDescription,
        peek = peekVisibility
            ?.takeIf { config.appearance == PdfWorkspaceAppearance.PostScanBoard && config.pagingEnabled }
            ?.takeIf { pageIndex + 1 < uiState.pageCount }
            ?.let { PdfViewerPagePeek(slot = uiState.slots[pageIndex + 1] ?: PdfViewerPageSlot.Empty, visibility = it) }
    )

    fun pageItemCallbacks(pageIndex: Int) = PdfViewerPageItemCallbacks(
        onPageNeedsRender = { callbacks.onPageNeedsRender(pageIndex, targetWidthPx) },
        onRetryPage = callbacks.onRetryPage?.let { retry -> { retry(pageIndex, targetWidthPx) } },
        onPageContentSettled = callbacks.onPageContentSettled,
        onZoomedChanged = { page, zoomed -> zoomedPages[page] = zoomed },
        onTransformStateChanged = { page, state ->
            if (state != null) pageTransforms[page] = state else pageTransforms.remove(page)
        }
    )

    // The page fits itself into the room each layout gives it: the pager's page height, or the
    // list's width.
    fun pageItemConfig() = PdfViewerPageItemConfig(
        zoom = config.zoom,
        pageOverlay = config.pageOverlay,
        keepScreenSize = config.keepPageScreenSize,
        focus = config.pageFocus,
        appearance = config.appearance
    )
}

/** How the host stacks the pages. The only layout choice a host still makes. */
enum class PdfWorkspacePageLayout { Vertical, Horizontal }

data class PdfWorkspaceCallbacks(
    val onVisiblePageChanged: (Int, Int) -> Unit,
    val onPageNeedsRender: (Int, Int) -> Unit = onVisiblePageChanged,
    val onRetryPage: ((Int, Int) -> Unit)? = null,
    val onPageContentSettled: (Int) -> Unit = noOp1()
)

/**
 * What a host may still decide. Appearance is deliberately absent: colours,
 * spacing, the loading, error and retry treatment and the page counter belong to
 * [PdfWorkspaceMetrics] and this module, so both consumers cannot drift apart
 * again.
 */
data class PdfWorkspaceConfig(
    val pageLayout: PdfWorkspacePageLayout = PdfWorkspacePageLayout.Vertical,
    /** How visible the surface's own chrome is - the host fades it with the rest of its own. */
    val chromeAlpha: Float = 1f,
    /**
     * Whether the user may move between pages.
     *
     * False for a host that is showing a still rather than driving a session: the page counter
     * still says how many pages the document has, but there is nothing behind the surface that
     * could render the ones it is not holding.
     */
    val pagingEnabled: Boolean = true,
    val rotationRequests: Map<Int, Int> = emptyMap(),
    /** Which gestures zoom a page; the editor zooms by pinch only, so a tap is never delayed. */
    val zoom: DocumentPageZoomGestures = DocumentPageZoomGestures.PinchAndDoubleTap,
    val pageIndicatorFormat: PdfViewerPageIndicatorFormat = PdfViewerPageIndicatorFormat.Words,
    /**
     * Drawn over each page, inside its zoom, so it shares the page's coordinates. [scale] is
     * the page's current zoom: an overlay that wants something to keep its size on screen -
     * a touch target, a stroke - divides by it.
     */
    val pageOverlay: @Composable BoxScope.(pageIndex: Int, scale: Float) -> Unit = NoPageOverlay,
    /**
     * While this says so, a page whose viewport narrows (the keyboard) is drawn larger by as
     * much, so what is on it keeps its size on screen, and it keeps the render width it had at
     * rest. Read in layout, when the page is placed.
     */
    val keepPageScreenSize: () -> Boolean = NeverKeepScreenSize,
    /** The rect of the page, as fractions of its size, that keeps its place in the window meanwhile. */
    val pageFocus: () -> Rect? = NoPageFocus,
    /**
     * Whether a page the user has zoomed in offers "Fit page" in the tray's top-left corner. The
     * Fill and Sign editor only: the plain viewer fits a page with a double tap.
     */
    val offersFitPage: Boolean = false,
    /** The surface's look: post-scan picks [PdfWorkspaceAppearance.PostScanBoard], reading Detail [PdfWorkspaceAppearance.DetailBoard]. */
    val appearance: PdfWorkspaceAppearance = PdfWorkspaceAppearance.Standard
)

/** The shared empty overlay: a default lambda literal would make two equal configs unequal. */
internal val NoPageOverlay: @Composable BoxScope.(pageIndex: Int, scale: Float) -> Unit = { _, _ -> }

private fun LazyListState.centerVisibleItemIndex(): Int {
    val layoutInfo = layoutInfo
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    return layoutInfo.visibleItemsInfo
        .minByOrNull { item -> kotlin.math.abs(item.offset + item.size / 2 - viewportCenter) }
        ?.index
        ?: firstVisibleItemIndex
}
