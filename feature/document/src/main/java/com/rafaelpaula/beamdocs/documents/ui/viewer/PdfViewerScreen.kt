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
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageIndicator
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerTopBarTraversalIndex
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceConfig
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceContent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PdfViewerScreen(
    state: PdfViewerScreenState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    callbacks: PdfViewerScreenCallbacks
) {
    val uiState = state.uiState
    val isPreparingShare = state.isPreparingShare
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
                        modifier = Modifier.pointerInput(callbacks.onSharePress, isPreparingShare) {
                            if (!isPreparingShare) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    callbacks.onSharePress()
                                }
                            }
                        },
                        onClick = callbacks.onShareClick,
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
                    IconButton(onClick = callbacks.onPrintClick) {
                        Icon(
                            imageVector = BeamIcons.Print,
                            contentDescription = stringResource(R.string.post_scan_action_print)
                        )
                    }
                    IconButton(onClick = callbacks.onOpenExternallyClick) {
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
                callbacks = PdfWorkspaceCallbacks(
                    onVisiblePageChanged = callbacks.onVisiblePageChanged,
                    onPageNeedsRender = callbacks.onPageNeedsRender,
                    onRetryPage = callbacks.onVisiblePageChanged
                ),
                modifier = Modifier.fillMaxSize(),
                config = PdfWorkspaceConfig(
                    rotationRequests = rotationRequests,
                    backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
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

internal data class PdfViewerScreenState(
    val uiState: PdfViewerUiState,
    val isPreparingShare: Boolean
)

internal data class PdfViewerScreenCallbacks(
    val onVisiblePageChanged: (Int, Int) -> Unit,
    val onPageNeedsRender: (Int, Int) -> Unit,
    val onSharePress: () -> Unit,
    val onShareClick: () -> Unit,
    val onPrintClick: () -> Unit,
    val onOpenExternallyClick: () -> Unit
)
