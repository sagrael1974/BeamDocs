package com.rafaelpaula.beamdocs.documents.ui.viewer

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.print.PrintAttributes
import android.print.PrintManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
import kotlinx.coroutines.flow.distinctUntilChanged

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

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PdfViewerEvent.OpenExternally ->
                    handleOpenExternally(context, event.document, snackbarHostState)

                is PdfViewerEvent.PrintDocument ->
                    handlePrint(context, event.document, event.jobName, snackbarHostState)

                is PdfViewerEvent.ShareDocument ->
                    handleShare(context, event.document, snackbarHostState)

                is PdfViewerEvent.ShowError ->
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onBackgroundedOrLocked()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onBackgroundedOrLocked()
        }
    }

    PdfViewerScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onVisiblePageChanged = viewModel::onVisiblePageChanged,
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
    onNavigateBack: () -> Unit,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onShareClick: () -> Unit,
    onPrintClick: () -> Unit,
    onOpenExternallyClick: () -> Unit
) {
    val listState = rememberLazyListState()
    val rotationRequests = remember { mutableStateMapOf<Int, Int>() }
    val density = LocalDensity.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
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
                    IconButton(onClick = onShareClick) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = stringResource(R.string.cd_share_document)
                        )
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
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

            LaunchedEffect(listState, uiState.pageCount, targetWidthPx) {
                snapshotFlow { listState.firstVisibleItemIndex }
                    .distinctUntilChanged()
                    .collect { pageIndex ->
                        onVisiblePageChanged(pageIndex, targetWidthPx)
                    }
            }

            when {
                uiState.viewerError != null -> PdfViewerErrorContent()
                else -> LazyColumn(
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
                        val slot = if (uiState.pageCount == 0) {
                            PdfViewerPageSlot.Loading
                        } else {
                            uiState.slots[pageIndex] ?: PdfViewerPageSlot.Empty
                        }
                        PdfViewerPageItem(
                            pageIndex = pageIndex,
                            slot = slot,
                            thumbnailUri = uiState.thumbnailUri.takeIf { pageIndex == 0 },
                            rotationRequest = rotationRequests[pageIndex] ?: 0
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfViewerPageItem(
    pageIndex: Int,
    slot: PdfViewerPageSlot,
    thumbnailUri: String?,
    rotationRequest: Int
) {
    val transformState = remember(pageIndex) { PageTransformState() }
    LaunchedEffect(rotationRequest) {
        if (rotationRequest > 0) {
            transformState.rotateClockwise()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(DefaultPdfPageAspectRatio),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(BeamRadius.md),
        tonalElevation = 1.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pageIndex) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        transformState.applyTransform(pan = pan, zoom = zoom)
                    }
                }
                .padding(BeamUi.space8),
            contentAlignment = Alignment.Center
        ) {
            when (slot) {
                PdfViewerPageSlot.Empty,
                PdfViewerPageSlot.Loading -> PdfViewerPlaceholder(thumbnailUri = thumbnailUri)

                is PdfViewerPageSlot.Error -> PdfViewerPageError()
                is PdfViewerPageSlot.Ready -> PdfPageBitmap(
                    bitmap = slot.bitmap,
                    transformState = transformState
                )
            }
        }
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
private fun PdfViewerPlaceholder(thumbnailUri: String?) {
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
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(BeamUi.space12)
                    .size(BeamUi.iconLg)
            )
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
                CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconLg))
            }
        }
    }
}

@Composable
private fun PdfViewerPageError() {
    Row(
        modifier = Modifier.padding(BeamUi.space20),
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

    fun applyTransform(pan: Offset, zoom: Float) {
        val newScale = (scale * zoom).coerceIn(MinScale, MaxScale)
        scale = newScale
        offset = if (newScale <= MinScale) {
            Offset.Zero
        } else {
            offset + pan
        }
    }

    fun rotateClockwise() {
        rotationDegrees = (rotationDegrees + QuarterTurnDegrees) % FullTurnDegrees
    }
}

private suspend fun handleShare(
    context: Context,
    document: DocumentItem,
    snackbarHostState: SnackbarHostState
) {
    val intent = ShareManager(context).buildShareIntent(document.toShareableDocument())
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
    snackbarHostState: SnackbarHostState
) {
    val intent = ShareManager(context).buildViewIntent(document.toShareableDocument())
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
    snackbarHostState: SnackbarHostState
) {
    val adapter = ShareManager(context).buildPrintAdapter(document.toShareableDocument(), jobName)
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
private const val MaxScale = 5f
private const val QuarterTurnDegrees = 90
private const val FullTurnDegrees = 360
private const val MinRenderWidthPx = 600
private const val DefaultPdfPageAspectRatio = 0.707f
