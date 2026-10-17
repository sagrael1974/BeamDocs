package com.rafaelpaula.beamdocs.signatures.ui


import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SignedCopy

/**
 * The signing feature's binding of the host-facing [InPlaceSigningUi] contract.
 * The document detail screen reaches signing only through this, so `:feature:document`
 * never depends on `:feature:signatures`; the composition root installs it into
 * [com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi].
 */
object SignaturesInPlaceSigningUi : InPlaceSigningUi {

    @Composable
    override fun rememberSession(
        documentId: Long,
        currentPageIndex: Int?,
        snackbarHostState: SnackbarHostState,
        onExit: () -> Unit,
        onSignedCopySaved: (SignedCopy) -> Unit,
        onNavigateToCapacityPaywall: () -> Unit,
    ): InPlaceSigningSession = rememberInPlaceSigningSession(
        documentId = documentId,
        currentPageIndex = currentPageIndex,
        snackbarHostState = snackbarHostState,
        onExit = onExit,
        onSignedCopySaved = onSignedCopySaved,
        onNavigateToCapacityPaywall = onNavigateToCapacityPaywall
    )

    @Composable
    override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, onChangeSignature: () -> Unit) {
        SigningPageOverlay(
            signing = session.asSignDocumentSession(),
            pageIndex = pageIndex,
            onChangeSignature = onChangeSignature
        )
    }

    @Composable
    override fun SourceSheetContent(session: InPlaceSigningSession, modifier: Modifier) {
        SignatureSourceSheetContent(session = session.asSignDocumentSession(), modifier = modifier)
    }

    @Composable
    override fun ActionBar(session: InPlaceSigningSession, modifier: Modifier) {
        val signing = session.asSignDocumentSession()
        val unavailableReason = signing.state.unavailableReason
        if (unavailableReason != null) {
            SigningUnavailableCard(reason = unavailableReason, onBack = signing.onCancel, modifier = modifier)
        } else {
            SignatureActionBar(session = signing, modifier = modifier)
        }
    }

    // Sessions only ever come from rememberSession above, so this is a programming
    // error rather than a state a host can reach.
    private fun InPlaceSigningSession.asSignDocumentSession(): SignDocumentSession =
        this as? SignDocumentSession
            ?: error("Session was not created by SignaturesInPlaceSigningUi.rememberSession")
}

/** [pageIndex]'s signature and elements, wired to the session; nothing until a signature exists. */
@Composable
internal fun SigningPageOverlay(signing: SignDocumentSession, pageIndex: Int, onChangeSignature: () -> Unit) {
    val preview = signing.state.signaturePreview ?: return
    val elements = signing.elements
    SignatureOverlay(
        signatureBitmap = preview,
        elements = signing.state.elementsOn(pageIndex),
        selectedId = signing.state.selectedId,
        callbacks = SignatureOverlayCallbacks(
            element = elements.actions,
            onPageAspectRatio = signing.onPageAspectRatio,
            onChangeSignature = onChangeSignature,
            onEditElement = { id -> elements.onOpenTextDialog(StampTextRequest.Edit(id)) },
            onRemoveElement = elements.onRemove,
            textPreview = elements.textPreview
        )
    )
}

/**
 * Headless in-place signing session for the "1A" flow: it owns the
 * [SignDocumentViewModel] (load, event collection, scan/image launchers, draw +
 * signed-copy dialogs) but renders **no** page chrome. The host screen (document
 * detail) draws the shared PDF viewer itself and injects [SignatureOverlay] into
 * the viewer's `pageOverlay`, so signing reuses the already-rendered document
 * instead of a second pager. Callers read [SignDocumentSession.state] and wire
 * its callbacks into the overlay, the source sheet, and the bottom action bar.
 *
 * Call this only while signing is active; the ViewModel is scoped to the host's
 * navigation entry, so it survives entering/leaving signing within the screen.
 */
@Composable
internal fun rememberInPlaceSigningSession(
    documentId: Long,
    currentPageIndex: Int?,
    snackbarHostState: SnackbarHostState,
    onExit: () -> Unit,
    onSignedCopySaved: (SignedCopy) -> Unit,
    onNavigateToCapacityPaywall: () -> Unit,
    viewModel: SignDocumentViewModel = hiltViewModel()
): SignDocumentSession {
    var showDrawDialog by remember { mutableStateOf(false) }
    // Plain remember, like the draw dialog: the request may point at document text, and
    // nothing of it belongs in saved instance state.
    var textRequest by remember { mutableStateOf<StampTextRequest?>(null) }
    val session = rememberSignDocumentSession(
        viewModel = viewModel,
        onDrawSignature = { showDrawDialog = true },
        onOpenTextDialog = { textRequest = it }
    )

    // Load once per document. Keyed on documentId ONLY: [currentPageIndex] just seeds
    // the entry page at first run — re-keying on it would reload on every page swipe and
    // wipe the placed signature. Ongoing page changes flow through onPageChanged instead.
    // The session key lets a rotation re-run this without resetting the session.
    val sessionKey = rememberSigningSessionKey()
    LaunchedEffect(documentId) {
        viewModel.load(documentId, sessionKey, currentPageIndex)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                SignDocumentEvent.NavigateBack -> onExit()
                SignDocumentEvent.NavigateToCapacityPaywall -> onNavigateToCapacityPaywall()
                // Terminal success: hand the new copy to the host, which decides the
                // destination (home vs. swap the viewer to the copy) and the confirmation
                // toast. No blocking dialog. Promotion already happened during placement.
                // The save read the copy back with its readable thumbnail; pass it on so
                // the host can show the page at once instead of a placeholder.
                is SignDocumentEvent.SignedCopyReady -> onSignedCopySaved(
                    SignedCopy(documentId = event.document.id, thumbnailUri = event.document.thumbnailUri)
                )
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

    textRequest?.let { request ->
        StampTextDialogHost(
            request = request,
            state = session.state,
            onAddText = viewModel::addTextElement,
            onEditText = viewModel::editTextElement,
            onClose = { textRequest = null }
        )
    }

    return session
}
