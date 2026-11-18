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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.contract.ZoomableDocumentTransformBox
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberDocumentPageTransformState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay

@Composable
fun PdfViewerRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    platform: PdfViewerRoutePlatform,
    viewModel: PdfViewerViewModel = hiltViewModel()
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var isPreparingShare by remember { mutableStateOf(false) }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PdfViewerEvent.OpenExternally ->
                    platform.openExternally(event.document, snackbarHostState)

                is PdfViewerEvent.PrintDocument ->
                    platform.print(event.document, event.jobName, snackbarHostState)

                is PdfViewerEvent.ShareDocument ->
                    try {
                        isPreparingShare = true
                        platform.share(event.document, snackbarHostState)
                    } finally {
                        isPreparingShare = false
                    }

                is PdfViewerEvent.PrepareShareDocument ->
                    platform.prepareShare(event.document)

                is PdfViewerEvent.ShowError ->
                    platform.showMessage(event.messageRes, snackbarHostState)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.restoreAfterBackgroundIfNeeded()
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onBackgroundedOrLocked()
                    platform.clearPreparedShare()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onBackgroundedOrLocked()
            platform.clearPreparedShare()
        }
    }

    PdfViewerScreen(
        state = PdfViewerScreenState(
            uiState = uiState,
            isPreparingShare = isPreparingShare
        ),
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        callbacks = PdfViewerScreenCallbacks(
            onVisiblePageChanged = viewModel::onVisiblePageChanged,
            onPageNeedsRender = viewModel::onPageNeedsRender,
            onSharePress = viewModel::onSharePress,
            onShareClick = viewModel::onShareClick,
            onPrintClick = viewModel::onPrintClick,
            onOpenExternallyClick = viewModel::onOpenExternallyClick
        )
    )
}

interface PdfViewerRoutePlatform {
    suspend fun share(document: DocumentItem, snackbarHostState: SnackbarHostState)
    suspend fun openExternally(document: DocumentItem, snackbarHostState: SnackbarHostState)
    suspend fun print(document: DocumentItem, jobName: String, snackbarHostState: SnackbarHostState)
    fun prepareShare(document: DocumentItem)
    fun clearPreparedShare()
    suspend fun showMessage(messageRes: Int, snackbarHostState: SnackbarHostState)
}
