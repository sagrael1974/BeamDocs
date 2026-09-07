package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.file.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun PdfWorkspaceContent(
    uiState: PdfViewerUiState,
    callbacks: PdfWorkspaceCallbacks,
    modifier: Modifier = Modifier,
    config: PdfWorkspaceConfig = PdfWorkspaceConfig()
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .background(config.resolvedBackgroundColor())
            .semantics {
                isTraversalGroup = true
                traversalIndex = PdfWorkspaceTraversalIndex
            }
    ) {
        val targetWidthPx = with(density) {
            val panelWidthPx = maxWidth.toPx().toInt()
            val widthPx = if (config.pageSizing == PdfWorkspacePageSizing.FitHeight) {
                PdfPreviewRenderWidthPolicy.fitHeightWidthPx(panelWidthPx, maxHeight.toPx().toInt())
            } else panelWidthPx
            PdfPreviewRenderWidthPolicy.bucketWidthPx(widthPx)
        }
        val model = PdfWorkspaceRenderModel(
            uiState = uiState,
            callbacks = callbacks,
            config = config,
            targetWidthPx = targetWidthPx,
            pageIndexes = remember(uiState.pageCount) {
                if (uiState.pageCount > 0) (0 until uiState.pageCount).toList() else listOf(0)
            }
        )
        when {
            uiState.viewerError != null -> PdfViewerErrorContent()
            config.pageLayout == PdfWorkspacePageLayout.Horizontal -> PdfHorizontalWorkspace(model)
            else -> PdfVerticalWorkspace(model)
        }
    }
}

@Composable
private fun PdfHorizontalWorkspace(model: PdfWorkspaceRenderModel) {
    val pagerState = rememberPagerState(pageCount = { model.uiState.pageCount.coerceAtLeast(1) })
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
        contentPadding = model.config.horizontalContentPadding,
        pageSpacing = model.config.pageSpacing
    ) { pageIndex ->
        Box(
            modifier = Modifier.fillMaxSize().padding(model.config.pageContentPadding),
            contentAlignment = model.config.pageContentAlignment
        ) {
            PdfViewerPageItem(
                state = model.pageItemState(pageIndex),
                callbacks = model.pageItemCallbacks(pageIndex),
                config = model.pageItemConfig(pageIndex, horizontal = true)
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
        contentPadding = model.config.pageContentPadding,
        verticalArrangement = Arrangement.spacedBy(model.config.pageSpacing)
    ) {
        items(model.pageIndexes, key = { "pdf-page-$it" }) { pageIndex ->
            PdfViewerPageItem(
                state = model.pageItemState(pageIndex),
                callbacks = model.pageItemCallbacks(pageIndex),
                config = model.pageItemConfig(pageIndex, horizontal = false)
            )
        }
    }
}

private data class PdfWorkspaceRenderModel(
    val uiState: PdfViewerUiState,
    val callbacks: PdfWorkspaceCallbacks,
    val config: PdfWorkspaceConfig,
    val targetWidthPx: Int,
    val pageIndexes: List<Int>
) {
    fun pageItemState(pageIndex: Int) = PdfViewerPageItemState(
        pageIndex = pageIndex,
        slot = if (uiState.pageCount == 0) PdfViewerPageSlot.Loading else uiState.slots[pageIndex] ?: PdfViewerPageSlot.Empty,
        thumbnailUri = uiState.thumbnailUri.takeIf { pageIndex == 0 && config.showThumbnailPlaceholder },
        rotationRequest = config.rotationRequests[pageIndex] ?: 0
    )

    fun pageItemCallbacks(pageIndex: Int) = PdfViewerPageItemCallbacks(
        onPageNeedsRender = { callbacks.onPageNeedsRender(pageIndex, targetWidthPx) },
        onRetryPage = callbacks.onRetryPage?.let { retry -> { retry(pageIndex, targetWidthPx) } },
        onPageContentSettled = callbacks.onPageContentSettled
    )

    @Composable
    fun pageItemConfig(pageIndex: Int, horizontal: Boolean) = PdfViewerPageItemConfig(
        modifier = if (horizontal) config.pageModifier() else Modifier.fillMaxWidth().aspectRatio(DefaultPdfPageAspectRatio),
        showLoadingIndicator = config.showLoadingIndicator,
        pageInnerPadding = config.pageInnerPadding,
        showEmptyPageSurface = config.showEmptyPageSurface,
        sharedModifier = config.sharedPageModifier(pageIndex),
        zoomEnabled = config.zoomEnabled,
        pageOverlay = config.pageOverlay
    )
}

enum class PdfWorkspacePageLayout { Vertical, Horizontal }

enum class PdfWorkspacePageSizing { FitInside, FitHeight, FitWidth, FillFrame }

data class PdfWorkspaceCallbacks(
    val onVisiblePageChanged: (Int, Int) -> Unit,
    val onPageNeedsRender: (Int, Int) -> Unit = onVisiblePageChanged,
    val onRetryPage: ((Int, Int) -> Unit)? = null,
    val onPageContentSettled: (Int) -> Unit = {}
)

data class PdfWorkspaceConfig(
    val pageLayout: PdfWorkspacePageLayout = PdfWorkspacePageLayout.Vertical,
    val pageSizing: PdfWorkspacePageSizing = PdfWorkspacePageSizing.FitHeight,
    val backgroundColor: Color? = null,
    val horizontalContentPadding: PaddingValues = PaddingValues(horizontal = BeamUi.space12),
    val pageContentPadding: PaddingValues = PaddingValues(horizontal = BeamUi.space12, vertical = BeamUi.space12),
    val pageContentAlignment: Alignment = Alignment.Center,
    val pageSpacing: Dp = BeamUi.space12,
    val pageInnerPadding: Dp = BeamUi.space8,
    val rotationRequests: Map<Int, Int> = emptyMap(),
    val showLoadingIndicator: Boolean = true,
    val showThumbnailPlaceholder: Boolean = true,
    val showEmptyPageSurface: Boolean = true,
    val sharedPageModifier: @Composable (Int) -> Modifier = { Modifier },
    val zoomEnabled: Boolean = true,
    val pageOverlay: @Composable BoxScope.(pageIndex: Int) -> Unit = {}
) {
    @Composable
    fun resolvedBackgroundColor(): Color = backgroundColor ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)

    fun pageModifier(): Modifier = when (pageSizing) {
        PdfWorkspacePageSizing.FitInside -> Modifier.aspectRatio(DefaultPdfPageAspectRatio)
        PdfWorkspacePageSizing.FitHeight -> Modifier.fillMaxHeight().aspectRatio(DefaultPdfPageAspectRatio)
        PdfWorkspacePageSizing.FitWidth -> Modifier.fillMaxWidth().aspectRatio(DefaultPdfPageAspectRatio)
        PdfWorkspacePageSizing.FillFrame -> Modifier.fillMaxSize()
    }
}

private fun LazyListState.centerVisibleItemIndex(): Int {
    val layoutInfo = layoutInfo
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    return layoutInfo.visibleItemsInfo
        .minByOrNull { item -> kotlin.math.abs(item.offset + item.size / 2 - viewportCenter) }
        ?.index
        ?: firstVisibleItemIndex
}
