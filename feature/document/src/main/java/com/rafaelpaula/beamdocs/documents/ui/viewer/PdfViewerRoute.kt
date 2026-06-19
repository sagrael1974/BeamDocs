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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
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
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.rememberShareManager
import kotlinx.coroutines.flow.distinctUntilChanged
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
                        shareManager.prepareShare(event.document.toShareableDocument())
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
                    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.compactPillPaddingVertical)) {
                        Text(
                            text = uiState.documentTitle.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (uiState.pageCount > 0) {
                            Text(
                                text = stringResource(
                                    R.string.pdf_viewer_page_indicator,
                                    uiState.visiblePage + 1,
                                    uiState.pageCount
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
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
                                imageVector = Icons.Default.Share,
                                contentDescription = stringResource(R.string.cd_share_document)
                            )
                        }
                    }
                    IconButton(onClick = onPrintClick) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = stringResource(R.string.post_scan_action_print)
                        )
                    }
                    IconButton(onClick = onOpenExternallyClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.open_pdf)
                        )
                    }
                    IconButton(
                        onClick = {
                            rotationRequests[uiState.visiblePage] = (rotationRequests[uiState.visiblePage] ?: 0) + 1
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.RotateRight,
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
        PdfWorkspaceContent(
            uiState = uiState,
            onVisiblePageChanged = onVisiblePageChanged,
            onPageNeedsRender = onPageNeedsRender,
            rotationRequests = rotationRequests,
            onRetryPage = onVisiblePageChanged,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}

@Composable
internal fun PdfWorkspaceContent(
    uiState: PdfViewerUiState,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onPageNeedsRender: (Int, Int) -> Unit = onVisiblePageChanged,
    modifier: Modifier = Modifier,
    pageLayout: PdfWorkspacePageLayout = PdfWorkspacePageLayout.Vertical,
    rotationRequests: Map<Int, Int> = emptyMap(),
    onRetryPage: ((Int, Int) -> Unit)? = null,
    showLoadingIndicator: Boolean = true
) {
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { uiState.pageCount.coerceAtLeast(1) })
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .semantics {
                isTraversalGroup = true
                traversalIndex = PdfWorkspaceTraversalIndex
            }
    ) {
        val targetWidthPx = with(density) {
            maxWidth.toPx().toInt().coerceAtLeast(MinRenderWidthPx)
        }
        val pageIndexes = remember(uiState.pageCount) {
            if (uiState.pageCount > 0) {
                (0 until uiState.pageCount).toList()
            } else {
                listOf(0)
            }
        }

        when {
            uiState.viewerError != null -> PdfViewerErrorContent()
            pageLayout == PdfWorkspacePageLayout.Horizontal -> {
                LaunchedEffect(pagerState, uiState.pageCount, targetWidthPx) {
                    snapshotFlow { pagerState.currentPage }
                        .distinctUntilChanged()
                        .collect { pageIndex ->
                            onVisiblePageChanged(pageIndex, targetWidthPx)
                        }
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = BeamUi.space12),
                    pageSpacing = BeamUi.space12
                ) { pageIndex ->
                    val slot = pageSlot(uiState = uiState, pageIndex = pageIndex)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = BeamUi.space12),
                        contentAlignment = Alignment.Center
                    ) {
                        PdfViewerPageItem(
                            pageIndex = pageIndex,
                            slot = slot,
                            thumbnailUri = uiState.thumbnailUri.takeIf { pageIndex == 0 },
                            rotationRequest = rotationRequests[pageIndex] ?: 0,
                            showLoadingIndicator = showLoadingIndicator,
                            onPageNeedsRender = { onPageNeedsRender(pageIndex, targetWidthPx) },
                            onRetryPage = onRetryPage?.let { retry ->
                                { retry(pageIndex, targetWidthPx) }
                            },
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(DefaultPdfPageAspectRatio)
                        )
                    }
                }
            }
            else -> {
                LaunchedEffect(listState, uiState.pageCount, targetWidthPx) {
                    snapshotFlow { listState.firstVisibleItemIndex }
                        .distinctUntilChanged()
                        .collect { pageIndex ->
                            onVisiblePageChanged(pageIndex, targetWidthPx)
                        }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = BeamUi.space12,
                        vertical = BeamUi.space12
                    ),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    items(
                        items = pageIndexes,
                        key = { pageIndex -> "pdf-page-$pageIndex" }
                    ) { pageIndex ->
                        PdfViewerPageItem(
                            pageIndex = pageIndex,
                            slot = pageSlot(uiState = uiState, pageIndex = pageIndex),
                            thumbnailUri = uiState.thumbnailUri.takeIf { pageIndex == 0 },
                            rotationRequest = rotationRequests[pageIndex] ?: 0,
                            showLoadingIndicator = showLoadingIndicator,
                            onPageNeedsRender = { onPageNeedsRender(pageIndex, targetWidthPx) },
                            onRetryPage = onRetryPage?.let { retry ->
                                { retry(pageIndex, targetWidthPx) }
                            }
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

private fun pageSlot(uiState: PdfViewerUiState, pageIndex: Int): PdfViewerPageSlot =
    if (uiState.pageCount == 0) {
        PdfViewerPageSlot.Loading
    } else {
        uiState.slots[pageIndex] ?: PdfViewerPageSlot.Empty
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
    onRetryPage: (() -> Unit)? = null
) {
    val transformState = remember(pageIndex) { PageTransformState() }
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

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(BeamRadius.md),
        tonalElevation = 1.dp
    ) {
        PdfPageTransformContainer(
            transformState = transformState,
            modifier = Modifier.fillMaxSize()
        ) {
            when (slot) {
                PdfViewerPageSlot.Empty,
                PdfViewerPageSlot.Loading -> PdfViewerPlaceholder(
                    thumbnailUri = thumbnailUri,
                    showLoadingIndicator = showLoadingIndicator
                )

                is PdfViewerPageSlot.Error -> PdfViewerPageError(onRetryPage = onRetryPage)
                is PdfViewerPageSlot.Ready -> PdfPageBitmap(
                    bitmap = slot.bitmap,
                    transformState = transformState
                )
            }
        }
    }
}

@Composable
private fun PdfPageTransformContainer(
    transformState: PageTransformState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier = modifier
            .onSizeChanged { containerSize = it }
            .pointerInput(transformState, containerSize) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        transformState.toggleZoom(tapOffset, containerSize)
                    }
                )
            }
            .then(
                if (transformState.isZoomed) {
                    Modifier.pointerInput(transformState, containerSize) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            transformState.pan(dragAmount, containerSize)
                        }
                    }
                } else {
                    Modifier
                }
            )
            .padding(BeamUi.space8),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun PdfPageBitmap(
    bitmap: Bitmap,
    transformState: PageTransformState
) {
    androidx.compose.foundation.Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = stringResource(R.string.cd_document_thumbnail),
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = transformState.scale
                scaleY = transformState.scale
                translationX = transformState.offset.x
                translationY = transformState.offset.y
                rotationZ = transformState.rotationDegrees.toFloat()
            }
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
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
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
                imageVector = Icons.Default.Description,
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

private class PageTransformState {
    var scale by mutableStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var rotationDegrees by mutableStateOf(0)
        private set

    val isZoomed: Boolean
        get() = scale > MinScale

    fun toggleZoom(tapOffset: Offset, containerSize: IntSize) {
        if (isZoomed) {
            resetZoom()
            return
        }

        scale = DoubleTapZoomScale
        offset = initialZoomOffset(tapOffset, containerSize)
            .coerceToBounds(containerSize, scale)
    }

    fun pan(delta: Offset, containerSize: IntSize) {
        if (!isZoomed) return
        offset = (offset + delta).coerceToBounds(containerSize, scale)
    }

    private fun resetZoom() {
        scale = MinScale
        offset = Offset.Zero
    }

    private fun initialZoomOffset(tapOffset: Offset, containerSize: IntSize): Offset {
        if (containerSize.width <= 0 || containerSize.height <= 0) return Offset.Zero
        val containerCenter = Offset(
            x = containerSize.width / 2f,
            y = containerSize.height / 2f
        )
        return (containerCenter - tapOffset) * (DoubleTapZoomScale - MinScale)
    }

    private fun Offset.coerceToBounds(containerSize: IntSize, currentScale: Float): Offset {
        if (currentScale <= MinScale || containerSize.width <= 0 || containerSize.height <= 0) {
            return Offset.Zero
        }
        val maxX = ((containerSize.width * (currentScale - MinScale)) / 2f).coerceAtLeast(0f)
        val maxY = ((containerSize.height * (currentScale - MinScale)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = x.coerceIn(-maxX, maxX),
            y = y.coerceIn(-maxY, maxY)
        )
    }

    fun rotateClockwise() {
        rotationDegrees = (rotationDegrees + QuarterTurnDegrees) % FullTurnDegrees
        if (!isZoomed) {
            offset = Offset.Zero
        }
    }
}

private suspend fun handleShare(
    context: Context,
    document: DocumentItem,
    snackbarHostState: SnackbarHostState,
    shareManager: ShareManager
) {
    val intent = shareManager.buildShareIntent(document.toShareableDocument(), awaitPrepared = true)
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
    val intent = shareManager.buildViewIntentAsync(document.toShareableDocument())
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
    val adapter = shareManager.buildPrintAdapterAsync(document.toShareableDocument(), jobName)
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

private const val MinScale = 1f
private const val DoubleTapZoomScale = 2f
private const val QuarterTurnDegrees = 90
private const val FullTurnDegrees = 360
private const val MinRenderWidthPx = 600
private const val DefaultPdfPageAspectRatio = 0.707f
private const val PdfViewerTopBarTraversalIndex = 0f
private const val PdfWorkspaceTraversalIndex = 1f
