package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DocumentDetailTopBar
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DetailTouchShield
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders

/**
 * Detail's background (`podglad-b-screen` row 3, board `B-Podglad`): `surface-low` in light, `surface` in dark,
 * drawn behind the top bar and the floating dock down through the navigation-bar inset.
 */
@Composable
@ReadOnlyComposable
internal fun detailScreenBackground(): Color = BeamColors.current.let { palette ->
    if (palette.isDark) palette.surface else palette.surfaceLow
}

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
    // While the shown document is being deleted, or the route is not the current entry (popped and
    // sliding out, or covered), the whole workspace keeps its look but takes no touch and leaves the
    // accessibility tree, until it leaves, the delete fails or it is current again. The Box is
    // always there, so the scaffold is not remounted when the flag flips.
    val isDeleting = (state.uiState as? DocumentDetailUiState.Success)?.isDeleting == true
    val blocksInput = isDeleting || !state.takesInput()
    Box {
        Scaffold(
            modifier = Modifier
                .documentWorkspaceTelemetry(
                    onPlaced = telemetry.onShellPlaced,
                    onFirstDraw = {
                        telemetry.onShellFirstDraw()
                        telemetry.onPreviewArtifactShown(previewArtifactName(chrome.previewPdfState))
                    }
                )
                .then(if (blocksInput) Modifier.clearAndSetSemantics { } else Modifier),
            // The editor keeps its own background with its own top bar (its layout waits for its slice).
            containerColor = if (holders.signingSession != null) palette.bg else detailScreenBackground(),
            topBar = {
                // Editing replaces the document's top bar with the editor's own row.
                val editingSession = holders.signingSession
                if (editingSession != null) {
                    DetailEditorTopBar(session = editingSession)
                } else if (state.showsOriginal) {
                    DocumentDetailTopBar(
                        title = stringResource(R.string.detail_original_title),
                        detailChromeVisible = state.detailChromeVisible,
                        detailChromeAlpha = chrome.detailChromeAlpha,
                        onBack = actions.onShowCurrent,
                        backLabel = stringResource(R.string.detail_action_back_to_current)
                    )
                } else {
                    DocumentDetailTopBar(
                        title = doc?.displayName ?: stringResource(R.string.detail_title),
                        // Only a loaded document has a name to change.
                        onTitleClick = if (doc != null) {
                            { holders.overlays.showRenameDialog = true }
                        } else {
                            null
                        },
                        // The star only for a loaded document (not while opening, in the Original or the editor).
                        isFavorite = doc?.isFavorite,
                        onFavoriteChange = { actions.onAction(DocumentDetailAction.ToggleFavorite(it)) },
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
        if (blocksInput) DetailTouchShield()
    }
}
