package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignDocumentRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToSignedDocument: (Long) -> Unit,
    onNavigateToCapacityPaywall: () -> Unit,
    viewModel: SignDocumentViewModel = hiltViewModel()
) {
    val palette = BeamColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    Scaffold(
        containerColor = palette.bg,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sign_document_title)) },
                navigationIcon = {
                    IconButton(onClick = viewModel::back) {
                        Icon(BeamIcons.Back, contentDescription = stringResource(R.string.cd_back_button))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg,
                    titleContentColor = palette.text,
                    navigationIconContentColor = palette.text
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        SignDocumentSessionHost(
            documentId = documentId,
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
            onExit = onNavigateBack,
            onOpenSignedDocument = onNavigateToSignedDocument,
            onNavigateToCapacityPaywall = onNavigateToCapacityPaywall,
            contentPadding = padding
        )
    }
}

/**
 * All signing-session wiring (ViewModel load, event collection, scan/image
 * launchers, draw + success dialogs) with the page body rendered into
 * [contentPadding]. Used by the standalone [SignDocumentRoute] (list entry points).
 * In-place signing on the detail screen uses [rememberInPlaceSigningSession] instead.
 */
@Composable
internal fun SignDocumentSessionHost(
    documentId: Long,
    viewModel: SignDocumentViewModel,
    snackbarHostState: SnackbarHostState,
    onExit: () -> Unit,
    onOpenSignedDocument: (Long) -> Unit,
    onNavigateToCapacityPaywall: () -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scannerClient = remember { ScannerClient(ScannerOptionsFactory()) }
    var showDrawDialog by remember { mutableStateOf(false) }

    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        when (val scanResult = scannerClient.parseResult(result.resultCode, result.data)) {
            is ScannerResult.PdfReady -> viewModel.saveSignatureFromPdf(scanResult.uri)
            else -> Unit
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.saveSignatureFromImage(OperationalUri.from(uri))
    }

    LaunchedEffect(documentId) {
        viewModel.load(documentId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                SignDocumentEvent.NavigateBack -> onExit()
                SignDocumentEvent.NavigateToCapacityPaywall -> onNavigateToCapacityPaywall()
                // Standalone entry has no post-scan intent, so it always behaves like the
                // detail branch: open the freshly signed copy. The destination shows the
                // "signed copy saved" confirmation (WS5), not this (now torn-down) screen.
                is SignDocumentEvent.SignedCopyReady -> onOpenSignedDocument(event.document.id)
                is SignDocumentEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
                is SignDocumentEvent.ShowSuccess -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    if (showDrawDialog) {
        DrawSignatureDialog(
            onDismiss = { showDrawDialog = false },
            onConfirm = { drawn ->
                showDrawDialog = false
                viewModel.useDrawnSignature(drawn)
            }
        )
    }

    SignDocumentBody(
        state = state,
        contentPadding = contentPadding,
        scrollToPage = viewModel.scrollToPage,
        onGoToFoundField = viewModel::goToFoundField,
        onPageChanged = viewModel::onPageChanged,
        renderPage = viewModel::renderPage,
        onDrawSignature = { showDrawDialog = true },
        onUseSavedSignature = viewModel::useSavedSignature,
        onScanSignature = {
            val activity = context as? Activity ?: return@SignDocumentBody
            scannerClient.startScan(
                activity = activity,
                pageLimit = 1,
                onLaunchRequest = scanLauncher::launch,
                onFailure = { _, _ -> }
            )
        },
        onPickSignature = { imageLauncher.launch("image/*") },
        onPlacementChange = viewModel::updatePlacement,
        onMoveSignature = viewModel::moveSignature,
        onResizeSignature = viewModel::resizeSignature,
        onPageAspectRatio = viewModel::onPageAspectRatio,
        onBack = viewModel::back,
        onCancel = viewModel::back,
        onCancelSave = viewModel::cancelSave,
        onSave = viewModel::saveSignedCopy,
        onSetPromoteOnSave = viewModel::setPromoteSignatureOnSave
    )
}


@Composable
internal fun SignDocumentBody(
    state: SignDocumentUiState,
    contentPadding: PaddingValues,
    scrollToPage: Flow<Int>,
    onGoToFoundField: () -> Unit,
    onPageChanged: (Int) -> Unit,
    renderPage: suspend (Int) -> Bitmap?,
    onDrawSignature: () -> Unit,
    onUseSavedSignature: () -> Unit,
    onScanSignature: () -> Unit,
    onPickSignature: () -> Unit,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    onPageAspectRatio: (Float) -> Unit,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    onCancelSave: () -> Unit,
    onSave: () -> Unit,
    onSetPromoteOnSave: (Boolean) -> Unit
) {
    when {
        state.isLoading -> Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }

        state.errorMessage != null -> Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(BeamUi.space24),
            contentAlignment = Alignment.Center
        ) {
            Text(state.errorMessage, textAlign = TextAlign.Center)
        }

        state.unavailableReason != null -> SigningUnavailableContent(
            reason = state.unavailableReason,
            onBack = onBack,
            modifier = Modifier.padding(contentPadding)
        )

        else -> SignContent(
            state = state,
            modifier = Modifier.padding(contentPadding),
            scrollToPage = scrollToPage,
            onGoToFoundField = onGoToFoundField,
            onPageChanged = onPageChanged,
            renderPage = renderPage,
            onDrawSignature = onDrawSignature,
            onUseSavedSignature = onUseSavedSignature,
            onScanSignature = onScanSignature,
            onPickSignature = onPickSignature,
            onPlacementChange = onPlacementChange,
            onMoveSignature = onMoveSignature,
            onResizeSignature = onResizeSignature,
            onPageAspectRatio = onPageAspectRatio,
            onCancel = onCancel,
            onCancelSave = onCancelSave,
            onSave = onSave,
            onSetPromoteOnSave = onSetPromoteOnSave
        )
    }
}
