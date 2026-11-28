package com.rafaelpaula.beamdocs.signatures.ui


import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.rememberReplacingSnackbarMessage
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode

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
        onRevisionSaved: (Long) -> Unit,
    ): InPlaceSigningSession = rememberInPlaceSigningSession(
        documentId = documentId,
        currentPageIndex = currentPageIndex,
        snackbarHostState = snackbarHostState,
        onExit = onExit,
        onRevisionSaved = onRevisionSaved
    )

    @Composable
    override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, scale: Float) {
        SigningPageOverlay(signing = session.asSignDocumentSession(), pageIndex = pageIndex, scale = scale)
    }

    @Composable
    override fun SourceSheetContent(session: InPlaceSigningSession, onSourceChosen: () -> Unit, modifier: Modifier) {
        SignatureSourceSheetContent(
            session = session.asSignDocumentSession(),
            onSourceChosen = onSourceChosen,
            modifier = modifier
        )
    }

    @Composable
    override fun SelectionToolbar(
        session: InPlaceSigningSession,
        mode: SelectionToolbarMode,
        onChangeSignature: () -> Unit,
        modifier: Modifier
    ) {
        when (mode) {
            SelectionToolbarMode.Floating -> SigningSelectionToolbar(
                session = session.asSignDocumentSession(),
                onChangeSignature = onChangeSignature,
                modifier = modifier
            )
            SelectionToolbarMode.Docked -> SigningDockedSelectionToolbar(
                session = session.asSignDocumentSession(),
                onChangeSignature = onChangeSignature,
                modifier = modifier
            )
        }
    }

    @Composable
    override fun ContextRow(session: InPlaceSigningSession, modifier: Modifier) {
        val signing = session.asSignDocumentSession()
        val unavailableReason = signing.state.unavailableReason
        if (unavailableReason != null) {
            SigningUnavailableCard(reason = unavailableReason, onBack = signing.onCancel, modifier = modifier)
        } else {
            SigningContextRow(session = signing, modifier = modifier)
        }
    }

    // Sessions only ever come from rememberSession above, so this is a programming
    // error rather than a state a host can reach.
    private fun InPlaceSigningSession.asSignDocumentSession(): SignDocumentSession =
        this as? SignDocumentSession
            ?: error("Session was not created by SignaturesInPlaceSigningUi.rememberSession")
}

/**
 * [pageIndex]'s elements, wired to the session; the signature is one of them when there is one.
 * [scale] is the page's zoom around the overlay.
 */
@Composable
internal fun SigningPageOverlay(signing: SignDocumentSession, pageIndex: Int, scale: Float) {
    val elements = signing.elements
    SignatureOverlay(
        scale = scale,
        signatureBitmap = signing.state.signaturePreview,
        elements = signing.shown.elementsOn(pageIndex),
        selectedId = signing.shown.selectedElementId,
        selectionAnchor = signing.selectionAnchor,
        callbacks = SignatureOverlayCallbacks(
            element = elements.actions,
            onPageAspectRatio = signing.onPageAspectRatio,
            onPageTap = signing::onPageTap,
            armedPrompt = signing.state.armedTool?.let { armedToolPrompt(it) },
            textPreview = elements.textPreview
        )
    )
}

/**
 * Headless in-place signing session for the "1A" flow: it owns the
 * [SignDocumentViewModel] (load, event collection, scan/image launchers, the draw
 * dialog, the unsaved-changes question) but renders **no** page chrome; text is typed in the context row's keyboard field. The host screen (document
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
    onRevisionSaved: (Long) -> Unit,
    viewModel: SignDocumentViewModel = hiltViewModel()
): SignDocumentSession {
    var showDrawDialog by remember { mutableStateOf(false) }
    val showNoPickerMessage = rememberReplacingSnackbarMessage(snackbarHostState)
    val noPickerMessage = stringResource(R.string.error_signature_photo_no_picker)
    val session = rememberSignDocumentSession(
        viewModel = viewModel,
        onDrawSignature = { showDrawDialog = true },
        onNoImagePicker = { showNoPickerMessage(noPickerMessage) }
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
                // Terminal success: the host leaves editing, shows the saved document and
                // confirms it. Promotion already happened during placement.
                is SignDocumentEvent.RevisionSaved -> onRevisionSaved(event.documentId)
                is SignDocumentEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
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
    SigningExitDialog(session)

    return session
}
