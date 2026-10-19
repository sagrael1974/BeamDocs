package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentDetailScaffold(
    state: DocumentDetailScreenState,
    chrome: DocumentDetailChrome,
    holders: DocumentDetailContentHolders,
    viewerCallbacks: DocumentDetailViewerCallbacks,
    telemetry: DocumentDetailTelemetryCallbacks,
    actions: DocumentDetailScreenActions
) {
    val palette = postScanPalette()
    val doc = (state.uiState as? DocumentDetailUiState.Success)?.document
    val isLoading = state.uiState is DocumentDetailUiState.Loading
    Scaffold(
        modifier = Modifier.documentWorkspaceTelemetry(
            onPlaced = telemetry.onShellPlaced,
            onFirstDraw = {
                telemetry.onShellFirstDraw()
                telemetry.onPreviewArtifactShown(previewArtifactName(chrome.previewPdfState))
            }
        ),
        containerColor = palette.bg,
        topBar = {
            // Editing replaces the document's top bar with the editor's own row.
            val editingSession = holders.signingSession
            if (editingSession != null) {
                DetailEditorTopBar(session = editingSession)
            } else if (state.showsOriginal) {
                DocumentDetailTopBar(
                    title = stringResource(R.string.detail_original_title),
                    isSignedCopy = false,
                    detailChromeVisible = state.detailChromeVisible,
                    detailChromeAlpha = chrome.detailChromeAlpha,
                    onBack = actions.onShowCurrent,
                    backLabel = stringResource(R.string.detail_action_back_to_current)
                )
            } else {
                DocumentDetailTopBar(
                    title = doc?.displayName ?: stringResource(R.string.detail_title),
                    isSignedCopy = doc?.isSignedCopy == true,
                    detailChromeVisible = state.detailChromeVisible,
                    detailChromeAlpha = chrome.detailChromeAlpha,
                    onBack = if (isLoading) {
                        detailLoadingBackAction(telemetry.onDetailBackTap, actions.onNavigateBack)
                    } else {
                        detailTopBarBackAction(holders.signing, holders.viewerState, actions.onAction)
                    }
                )
            }
        },
        // The dock is in content, so the snackbar must reserve its height itself.
        // A message already waiting in the shared host state shows once Loading
        // ends, as it did before Loading had a scaffold of its own.
        snackbarHost = {
            if (!isLoading) DetailSnackbarHost(holders.snackbarHostState)
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        DocumentDetailScaffoldContent(
            state = state,
            chrome = chrome,
            holders = holders,
            viewerCallbacks = viewerCallbacks,
            telemetry = telemetry,
            actions = actions,
            modifier = Modifier.fillMaxSize().padding(padding)
        )
    }
}
