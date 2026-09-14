package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import androidx.hilt.navigation.compose.hiltViewModel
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
        snackbarHost = { BeamSnackbarHost(snackbarHostState) }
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
 * In-place signing on the detail screen uses [rememberInPlaceSigningSession] instead;
 * both build the same [SignDocumentSession] through [rememberSignDocumentSession].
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
    var showDrawDialog by remember { mutableStateOf(false) }
    val session = rememberSignDocumentSession(
        viewModel = viewModel,
        onDrawSignature = { showDrawDialog = true }
    )

    // The session key lets a rotation re-run this without resetting the session.
    val sessionKey = rememberSigningSessionKey()
    LaunchedEffect(documentId) {
        viewModel.load(documentId, sessionKey)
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
        session = session,
        contentPadding = contentPadding,
        scrollToPage = viewModel.scrollToPage,
        renderPage = viewModel::renderPage,
        onBack = viewModel::back
    )
}


@Composable
internal fun SignDocumentBody(
    session: SignDocumentSession,
    contentPadding: PaddingValues,
    scrollToPage: Flow<Int>,
    renderPage: suspend (Int) -> Bitmap?,
    onBack: () -> Unit
) {
    val state = session.state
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
            session = session,
            modifier = Modifier.padding(contentPadding),
            scrollToPage = scrollToPage,
            renderPage = renderPage
        )
    }
}
