package com.rafaelpaula.beamdocs.signatures.ui


import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession

/**
 * State + callbacks of one signing session, independent of where it is hosted: the
 * standalone [SignDocumentRoute] and the detail screen's in-place flow build the
 * same session and hand it to the same composables. It is also what the host-facing
 * [InPlaceSigningSession] contract exposes to `:feature:document`, which sees only
 * the interface.
 *
 * Screens take this instead of a callback per action, so there is one description of
 * what a user can do while signing rather than one per entry point.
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

/**
 * Binds [viewModel] into a [SignDocumentSession], including the scan and photo-picker
 * launchers the signature sources need. Both hosts build their session here, so the
 * two entry points cannot drift apart in what an action does.
 *
 * Drawing is the one source the session cannot own: the dialog is host chrome, so the
 * host raises it through [onDrawSignature] and feeds the result back to the ViewModel.
 * Loading the document, collecting events and showing dialogs stay with the host.
 */
@Composable
internal fun rememberSignDocumentSession(
    viewModel: SignDocumentViewModel,
    onDrawSignature: () -> Unit
): SignDocumentSession {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scannerClient = remember { ScannerClient(ScannerOptionsFactory()) }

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

    return remember(state) {
        SignDocumentSession(
            state = state,
            onDrawSignature = onDrawSignature,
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
