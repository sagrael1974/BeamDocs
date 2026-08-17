package com.rafaelpaula.beamdocs.documents.ui.viewer

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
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
import androidx.compose.ui.platform.LocalContext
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
fun PdfViewerRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    viewModel: PdfViewerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val routeScope = rememberCoroutineScope()
    val shareManager = rememberShareManager(context)
    var isPreparingShare by remember { mutableStateOf(false) }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PdfViewerEvent.OpenExternally ->
                    handleOpenExternally(context, event.document, snackbarHostState, shareManager)

                is PdfViewerEvent.PrintDocument ->
                    handlePrint(context, event.document, event.jobName, snackbarHostState, shareManager)

                is PdfViewerEvent.ShareDocument ->
                    try {
                        isPreparingShare = true
                        handleShare(context, event.document, snackbarHostState, shareManager)
                    } finally {
                        isPreparingShare = false
                    }

                is PdfViewerEvent.PrepareShareDocument ->
                    routeScope.launch {
                        event.document.toShareableDocument()?.let { shareManager.prepareShare(it) }
                    }

                is PdfViewerEvent.ShowError ->
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.restoreAfterBackgroundIfNeeded()
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onBackgroundedOrLocked()
                    shareManager.clearPreparedShare()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onBackgroundedOrLocked()
            shareManager.clearPreparedShare()
        }
    }

    PdfViewerScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        isPreparingShare = isPreparingShare,
        onNavigateBack = onNavigateBack,
        onVisiblePageChanged = viewModel::onVisiblePageChanged,
        onPageNeedsRender = viewModel::onPageNeedsRender,
        onSharePress = viewModel::onSharePress,
        onShareClick = viewModel::onShareClick,
        onPrintClick = viewModel::onPrintClick,
        onOpenExternallyClick = viewModel::onOpenExternallyClick
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PdfViewerScreen(
    uiState: PdfViewerUiState,
    snackbarHostState: SnackbarHostState,
    isPreparingShare: Boolean,
    onNavigateBack: () -> Unit,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onPageNeedsRender: (Int, Int) -> Unit,
    onSharePress: () -> Unit,
    onShareClick: () -> Unit,
    onPrintClick: () -> Unit,
    onOpenExternallyClick: () -> Unit
) {
    val rotationRequests = remember { mutableStateMapOf<Int, Int>() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                modifier = Modifier.semantics {
                    isTraversalGroup = true
                    traversalIndex = PdfViewerTopBarTraversalIndex
                },
                title = {
                    Text(
                        text = uiState.documentTitle.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = BeamIcons.Back,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                actions = {
                    IconButton(
                        modifier = Modifier.pointerInput(onSharePress, isPreparingShare) {
                            if (!isPreparingShare) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    onSharePress()
                                }
                            }
                        },
                        onClick = onShareClick,
                        enabled = !isPreparingShare
                    ) {
                        if (isPreparingShare) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(BeamUi.iconMd),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = BeamIcons.Share,
                                contentDescription = stringResource(R.string.cd_share_document)
                            )
                        }
                    }
                    IconButton(onClick = onPrintClick) {
                        Icon(
                            imageVector = BeamIcons.Print,
                            contentDescription = stringResource(R.string.post_scan_action_print)
                        )
                    }
                    IconButton(onClick = onOpenExternallyClick) {
                        Icon(
                            imageVector = BeamIcons.External,
                            contentDescription = stringResource(R.string.open_pdf)
                        )
                    }
                    IconButton(
                        onClick = {
                            rotationRequests[uiState.visiblePage] = (rotationRequests[uiState.visiblePage] ?: 0) + 1
                        }
                    ) {
                        Icon(
                            imageVector = BeamIcons.Processing,
                            contentDescription = stringResource(R.string.pdf_viewer_rotate_view)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PdfWorkspaceContent(
                uiState = uiState,
                onVisiblePageChanged = onVisiblePageChanged,
                onPageNeedsRender = onPageNeedsRender,
                rotationRequests = rotationRequests,
                onRetryPage = onVisiblePageChanged,
                modifier = Modifier.fillMaxSize()
            )
            if (uiState.pageCount > 0) {
                PdfViewerPageIndicator(
                    visiblePage = uiState.visiblePage,
                    pageCount = uiState.pageCount,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = BeamUi.space12, end = BeamUi.space12)
                )
            }
        }
    }
}

@Composable
internal fun PdfWorkspaceContent(
    uiState: PdfViewerUiState,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onPageNeedsRender: (Int, Int) -> Unit = onVisiblePageChanged,
    modifier: Modifier = Modifier,
    pageLayout: PdfWorkspacePageLayout = PdfWorkspacePageLayout.Vertical,
    pageSizing: PdfWorkspacePageSizing = PdfWorkspacePageSizing.FitHeight,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
    horizontalContentPadding: PaddingValues = PaddingValues(horizontal = BeamUi.space12),
    pageContentPadding: PaddingValues = PaddingValues(
        horizontal = BeamUi.space12,
        vertical = BeamUi.space12
    ),
    pageContentAlignment: Alignment = Alignment.Center,
    pageSpacing: Dp = BeamUi.space12,
    pageInnerPadding: Dp = BeamUi.space8,
    rotationRequests: Map<Int, Int> = emptyMap(),
    onRetryPage: ((Int, Int) -> Unit)? = null,
    showLoadingIndicator: Boolean = true,
    showThumbnailPlaceholder: Boolean = true,
    showEmptyPageSurface: Boolean = true,
    onPageContentSettled: (Int) -> Unit = {},
    sharedPageModifier: @Composable (Int) -> Modifier = { Modifier },
    // When false, pages don't zoom/pan and any zoom is reset — in-place signing
    // keeps the page fixed while an overlay owns drag/pinch.
    zoomEnabled: Boolean = true,
    // Overlay drawn on top of each page's bitmap, inside the page's own transform
    // box, so it shares the page coordinate space (and rides zoom/pan). Default
    // no-op. In-place signing renders its interactive signature layer here for the
    // current page instead of mounting a second pager.
    pageOverlay: @Composable BoxScope.(pageIndex: Int) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { uiState.pageCount.coerceAtLeast(1) })
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .background(backgroundColor)
            .semantics {
                isTraversalGroup = true
                traversalIndex = PdfWorkspaceTraversalIndex
            }
    ) {
        // Match the width the prediction (PdfPreviewRenderWidthPolicy) targets so
        // the measurement-driven render deduplicates instead of re-rendering
        // page 0 (F4). FitHeight is inscribed in the panel height at the A4
        // ratio, so it is narrower than the raw panel width (F5). This measured
        // width stays authoritative; the prediction only tries to match it.
        val targetWidthPx = with(density) {
            val panelWidthPx = maxWidth.toPx().toInt()
            val effectiveWidthPx = when (pageSizing) {
                PdfWorkspacePageSizing.FitHeight ->
                    PdfPreviewRenderWidthPolicy.fitHeightWidthPx(panelWidthPx, maxHeight.toPx().toInt())
                else -> panelWidthPx
            }
            PdfPreviewRenderWidthPolicy.bucketWidthPx(effectiveWidthPx)
        }
        val pageIndexes = remember(uiState.pageCount) {
            if (uiState.pageCount > 0) {
                (0 until uiState.pageCount).toList()
            } else {
                listOf(0)
            }
        }
        val pageScrollRequest = uiState.pageScrollRequest
        var handledPageScrollRequestId by remember { mutableStateOf<Long?>(null) }
        val hasPendingPageScrollRequest =
            pageScrollRequest != null &&
                handledPageScrollRequestId != pageScrollRequest.id &&
                uiState.pageCount > 0

        when {
            uiState.viewerError != null -> PdfViewerErrorContent()
            pageLayout == PdfWorkspacePageLayout.Horizontal -> {
                LaunchedEffect(pagerState, pageScrollRequest?.id, uiState.pageCount) {
                    val request = pageScrollRequest ?: return@LaunchedEffect
                    if (uiState.pageCount <= 0 || handledPageScrollRequestId == request.id) return@LaunchedEffect
                    pagerState.scrollToPage(
                        request.pageIndex.coerceIn(0, (uiState.pageCount - 1).coerceAtLeast(0))
                    )
                    handledPageScrollRequestId = request.id
                }
                LaunchedEffect(
                    pagerState,
                    uiState.pageCount,
                    targetWidthPx,
                    pageScrollRequest?.id,
                    handledPageScrollRequestId
                ) {
                    if (hasPendingPageScrollRequest) return@LaunchedEffect
                    snapshotFlow { pagerState.currentPage }
                        .distinctUntilChanged()
                        .collect { pageIndex ->
                            onVisiblePageChanged(pageIndex, targetWidthPx)
                        }
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = horizontalContentPadding,
                    pageSpacing = pageSpacing
                ) { pageIndex ->
                    val slot = pageSlot(uiState = uiState, pageIndex = pageIndex)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(pageContentPadding),
                        contentAlignment = pageContentAlignment
                    ) {
                        PdfViewerPageItem(
                            pageIndex = pageIndex,
                            slot = slot,
                            thumbnailUri = uiState.thumbnailUri.takeIf {
                                pageIndex == 0 && showThumbnailPlaceholder
                            },
                            rotationRequest = rotationRequests[pageIndex] ?: 0,
                            showLoadingIndicator = showLoadingIndicator,
                            onPageNeedsRender = { onPageNeedsRender(pageIndex, targetWidthPx) },
                            onRetryPage = onRetryPage?.let { retry ->
                                { retry(pageIndex, targetWidthPx) }
                            },
                            showEmptyPageSurface = showEmptyPageSurface,
                            onPageContentSettled = onPageContentSettled,
                            modifier = when (pageSizing) {
                                PdfWorkspacePageSizing.FitInside -> Modifier
                                    .aspectRatio(DefaultPdfPageAspectRatio)
                                PdfWorkspacePageSizing.FitHeight -> Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(DefaultPdfPageAspectRatio)
                                PdfWorkspacePageSizing.FitWidth -> Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(DefaultPdfPageAspectRatio)
                                PdfWorkspacePageSizing.FillFrame -> Modifier
                                    .fillMaxSize()
                            },
                            pageInnerPadding = pageInnerPadding,
                            sharedModifier = sharedPageModifier(pageIndex),
                            zoomEnabled = zoomEnabled,
                            pageOverlay = pageOverlay
                        )
                    }
                }
            }
            else -> {
                LaunchedEffect(listState, pageScrollRequest?.id, uiState.pageCount) {
                    val request = pageScrollRequest ?: return@LaunchedEffect
                    if (uiState.pageCount <= 0 || handledPageScrollRequestId == request.id) return@LaunchedEffect
                    listState.scrollToItem(
                        request.pageIndex.coerceIn(0, (uiState.pageCount - 1).coerceAtLeast(0))
                    )
                    handledPageScrollRequestId = request.id
                }
                LaunchedEffect(
                    listState,
                    uiState.pageCount,
                    targetWidthPx,
                    pageScrollRequest?.id,
                    handledPageScrollRequestId
                ) {
                    if (hasPendingPageScrollRequest) return@LaunchedEffect
                    snapshotFlow { listState.centerVisibleItemIndex() }
                        .distinctUntilChanged()
                        .collect { pageIndex ->
                            onVisiblePageChanged(pageIndex, targetWidthPx)
                        }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = pageContentPadding,
                    verticalArrangement = Arrangement.spacedBy(pageSpacing)
                ) {
                    items(
                        items = pageIndexes,
                        key = { pageIndex -> "pdf-page-$pageIndex" }
                    ) { pageIndex ->
                        PdfViewerPageItem(
                            pageIndex = pageIndex,
                            slot = pageSlot(uiState = uiState, pageIndex = pageIndex),
                            thumbnailUri = uiState.thumbnailUri.takeIf {
                                pageIndex == 0 && showThumbnailPlaceholder
                            },
                            rotationRequest = rotationRequests[pageIndex] ?: 0,
                            showLoadingIndicator = showLoadingIndicator,
                            onPageNeedsRender = { onPageNeedsRender(pageIndex, targetWidthPx) },
                            onRetryPage = onRetryPage?.let { retry ->
                                { retry(pageIndex, targetWidthPx) }
                            },
                            pageInnerPadding = pageInnerPadding,
                            showEmptyPageSurface = showEmptyPageSurface,
                            onPageContentSettled = onPageContentSettled,
                            sharedModifier = sharedPageModifier(pageIndex)
                        )
                    }
                }
            }
        }
    }
}

internal enum class PdfWorkspacePageLayout {
    Vertical,
    Horizontal
}

internal enum class PdfWorkspacePageSizing {
    FitInside,
    FitHeight,
    FitWidth,
    FillFrame
}

private fun pageSlot(uiState: PdfViewerUiState, pageIndex: Int): PdfViewerPageSlot =
    if (uiState.pageCount == 0) {
        PdfViewerPageSlot.Loading
    } else {
        uiState.slots[pageIndex] ?: PdfViewerPageSlot.Empty
    }

private fun LazyListState.centerVisibleItemIndex(): Int {
    val layoutInfo = layoutInfo
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    return layoutInfo.visibleItemsInfo
        .minByOrNull { item ->
            val itemCenter = item.offset + item.size / 2
            kotlin.math.abs(itemCenter - viewportCenter)
        }
        ?.index
        ?: firstVisibleItemIndex
}

@Composable
private fun PdfViewerPageItem(
    pageIndex: Int,
    slot: PdfViewerPageSlot,
    thumbnailUri: String?,
    rotationRequest: Int,
    showLoadingIndicator: Boolean,
    onPageNeedsRender: (() -> Unit)?,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(DefaultPdfPageAspectRatio),
    onRetryPage: (() -> Unit)? = null,
    pageInnerPadding: Dp = BeamUi.space8,
    showEmptyPageSurface: Boolean = true,
    onPageContentSettled: (Int) -> Unit = {},
    sharedModifier: Modifier = Modifier,
    zoomEnabled: Boolean = true,
    pageOverlay: @Composable BoxScope.(pageIndex: Int) -> Unit = {}
) {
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
private fun PdfViewerPageIndicator(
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
private fun PdfViewerErrorContent() {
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

private suspend fun handleShare(
    context: Context,
    document: DocumentItem,
    snackbarHostState: SnackbarHostState,
    shareManager: ShareManager
) {
    val intent = document.toShareableDocument()?.let {
        shareManager.buildShareIntent(it, awaitPrepared = true)
    }
    if (intent == null) {
        snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
        return
    }
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (e: ActivityNotFoundException) {
        snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
    } catch (e: Exception) {
        snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
    }
}

private suspend fun handleOpenExternally(
    context: Context,
    document: DocumentItem,
    snackbarHostState: SnackbarHostState,
    shareManager: ShareManager
) {
    val intent = document.toShareableDocument()?.let { shareManager.buildViewIntentAsync(it) }
    if (intent == null) {
        snackbarHostState.showSnackbar(context.getString(R.string.error_open_no_app))
        return
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        snackbarHostState.showSnackbar(context.getString(R.string.error_open_no_app))
    } catch (e: Exception) {
        snackbarHostState.showSnackbar(context.getString(R.string.error_open_no_app))
    }
}

private suspend fun handlePrint(
    context: Context,
    document: DocumentItem,
    jobName: String,
    snackbarHostState: SnackbarHostState,
    shareManager: ShareManager
) {
    val adapter = document.toShareableDocument()?.let {
        shareManager.buildPrintAdapterAsync(it, jobName)
    }
    if (adapter == null) {
        snackbarHostState.showSnackbar(context.getString(R.string.error_print_failed))
        return
    }
    try {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        printManager.print(
            jobName,
            adapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
        )
    } catch (e: Exception) {
        snackbarHostState.showSnackbar(context.getString(R.string.error_print_failed))
    }
}

private const val PdfPageContentCrossfadeMillis = 120
private const val DefaultPdfPageAspectRatio = 0.707f
private val PdfViewerPageIndicatorMaxWidth = 132.dp
private const val PdfViewerTopBarTraversalIndex = 0f
private const val PdfViewerPageIndicatorTraversalIndex = 1.5f
private const val PdfWorkspaceTraversalIndex = 1f
