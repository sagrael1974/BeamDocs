package com.rafaelpaula.beamdocs.signatures.ui


import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi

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
        onSignedCopySaved: (newDocumentId: Long) -> Unit,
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
    override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int) {
        val signing = session.asSignDocumentSession()
        val preview = signing.state.signaturePreview ?: return
        SignatureOverlay(
            signatureBitmap = preview,
            placement = signing.state.placementFor(pageIndex),
            pageIndex = pageIndex,
            onPlacementChange = signing.onPlacementChange,
            onMoveSignature = signing.onMoveSignature,
            onResizeSignature = signing.onResizeSignature,
            onPageAspectRatio = signing.onPageAspectRatio
        )
    }

    @Composable
    override fun SourceSheetContent(session: InPlaceSigningSession, modifier: Modifier) {
        SignatureSourceSheetContent(session = session.asSignDocumentSession(), modifier = modifier)
    }

    @Composable
    override fun ActionBar(session: InPlaceSigningSession, modifier: Modifier) {
        SignatureActionBar(session = session.asSignDocumentSession(), modifier = modifier)
    }

    // Sessions only ever come from rememberSession above, so this is a programming
    // error rather than a state a host can reach.
    private fun InPlaceSigningSession.asSignDocumentSession(): SignDocumentSession =
        this as? SignDocumentSession
            ?: error("Session was not created by SignaturesInPlaceSigningUi.rememberSession")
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
    onSignedCopySaved: (newDocumentId: Long) -> Unit,
    onNavigateToCapacityPaywall: () -> Unit,
    viewModel: SignDocumentViewModel = hiltViewModel()
): SignDocumentSession {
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

    // Load once per document. Keyed on documentId ONLY: [currentPageIndex] just seeds
    // the entry page at first run — re-keying on it would reload on every page swipe and
    // wipe the placed signature. Ongoing page changes flow through onPageChanged instead.
    LaunchedEffect(documentId) {
        viewModel.load(documentId, currentPageIndex)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                SignDocumentEvent.NavigateBack -> onExit()
                SignDocumentEvent.NavigateToCapacityPaywall -> onNavigateToCapacityPaywall()
                // Terminal success: hand the new copy to the host, which decides the
                // destination (home vs. swap the viewer to the copy) and the confirmation
                // toast. No blocking dialog. Promotion already happened during placement.
                is SignDocumentEvent.SignedCopyReady -> onSignedCopySaved(event.document.id)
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

    return remember(state) {
        SignDocumentSession(
            state = state,
            onDrawSignature = { showDrawDialog = true },
            onUseSavedSignature = viewModel::useSavedSignature,
            onScanSignature = {
                val activity = context as? Activity ?: return@SignDocumentSession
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
            pageChanged = viewModel::onPageChanged,
            onGoToFoundField = viewModel::goToFoundField,
            onSave = viewModel::saveSignedCopy,
            onCancelSave = viewModel::cancelSave,
            onCancel = viewModel::back,
            onSetPromoteOnSave = viewModel::setPromoteSignatureOnSave
        )
    }
}

/**
 * State + callbacks behind the host-facing [InPlaceSigningSession] contract. The
 * detail host sees only the contract; the composables in this module bind the rest
 * to the shared viewer overlay, the source sheet and the bottom bar.
 */
@Stable
class SignDocumentSession(
    val state: SignDocumentUiState,
    val onDrawSignature: () -> Unit,
    val onUseSavedSignature: () -> Unit,
    val onScanSignature: () -> Unit,
    val onPickSignature: () -> Unit,
    val onPlacementChange: (SignaturePlacement) -> Unit,
    val onMoveSignature: (SignatureNudgeDirection) -> Unit,
    val onResizeSignature: (Float) -> Unit,
    val onPageAspectRatio: (Float) -> Unit,
    private val pageChanged: (Int) -> Unit,
    val onGoToFoundField: () -> Unit,
    val onSave: () -> Unit,
    val onCancelSave: () -> Unit,
    val onCancel: () -> Unit,
    val onSetPromoteOnSave: (Boolean) -> Unit
) : InPlaceSigningSession {
    override val isLoading: Boolean get() = state.isLoading

    override val hasSignature: Boolean get() = state.signaturePreview != null

    override fun onPageChanged(pageIndex: Int) = pageChanged(pageIndex)
}
