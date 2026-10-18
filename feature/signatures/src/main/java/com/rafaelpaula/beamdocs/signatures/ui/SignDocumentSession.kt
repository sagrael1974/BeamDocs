package com.rafaelpaula.beamdocs.signatures.ui


import android.app.Activity
import android.graphics.Bitmap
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
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind

/**
 * State + callbacks of one signing session. It is what the host-facing
 * [InPlaceSigningSession] contract exposes to `:feature:document`, which sees only
 * the interface; the signing composables read the concrete class.
 *
 * Screens take this instead of a callback per action, so there is one description of
 * what a user can do while signing rather than one per entry point.
 */
@Stable
class SignDocumentSession internal constructor(
    val state: SignDocumentUiState,
    val onDrawSignature: () -> Unit,
    val onUseSavedSignature: () -> Unit,
    val onScanSignature: () -> Unit,
    val onPickSignature: () -> Unit,
    internal val elements: SigningSessionElements,
    val onPageAspectRatio: (Float) -> Unit,
    private val pageChanged: (Int) -> Unit,
    val onSave: () -> Unit,
    val onCancelSave: () -> Unit,
    val onCancel: () -> Unit,
    val onSetPromoteOnSave: (Boolean) -> Unit
) : InPlaceSigningSession {
    override val isLoading: Boolean get() = state.isLoading

    val hasSignature: Boolean get() = state.hasSignature

    override val isUnavailable: Boolean get() = state.unavailableReason != null

    override val canSave: Boolean get() = state.canSave

    override val isSaving: Boolean get() = state.isSaving

    override val canAddElement: Boolean
        get() = !state.isLoading && !isUnavailable && state.opened != null &&
            !state.isSaving && !state.saveCompleted && state.canAddElement

    override fun onPageChanged(pageIndex: Int) = pageChanged(pageIndex)

    override val armedTool: SigningAddKind? get() = state.armedTool

    override fun armTool(kind: SigningAddKind) {
        if (state.armedTool == kind || canAddElement) elements.onArm(kind)
    }

    /**
     * A tap on the page outside every element. With a tool armed it adds there - a check mark at
     * once, text and dates through their dialog, which keeps the point - otherwise it clears the
     * selection.
     */
    internal fun onPageTap(point: PagePoint) {
        val armed = state.armedTool
        if (armed == null || !canAddElement) {
            elements.onClearSelection()
            return
        }
        when (armed) {
            SigningAddKind.Text -> elements.onOpenTextDialog(StampTextRequest.AddText(point))
            SigningAddKind.Date -> elements.onOpenTextDialog(StampTextRequest.AddDate(point))
            SigningAddKind.CheckMark -> elements.onAddCheckMark(point)
        }
    }

    override fun save() = onSave()

    // A save in flight is what closing aborts: the session stays, with its edits.
    override fun close() = if (state.isSaving) onCancelSave() else onCancel()
}

/**
 * What the user can do with the elements on the page. The signature is one of them, so
 * dragging, nudging and resizing it go through the same calls as for text.
 */
internal class SigningSessionElements(
    val actions: SigningElementActions,
    val onRemove: (Long) -> Unit,
    val onArm: (SigningAddKind) -> Unit,
    val onClearSelection: () -> Unit,
    val onAddCheckMark: (PagePoint) -> Unit,
    val onOpenTextDialog: (StampTextRequest) -> Unit,
    val textPreview: suspend (String) -> Bitmap?
)

/**
 * Binds [viewModel] into a [SignDocumentSession], including the scan and photo-picker
 * launchers the signature sources need.
 *
 * Drawing is the one source the session cannot own: the dialog is host chrome, so the
 * host raises it through [onDrawSignature] and feeds the result back to the ViewModel.
 * Loading the document, collecting events and showing dialogs stay with the host.
 */
@Composable
internal fun rememberSignDocumentSession(
    viewModel: SignDocumentViewModel,
    onDrawSignature: () -> Unit,
    onOpenTextDialog: (StampTextRequest) -> Unit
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
            elements = SigningSessionElements(
                actions = SigningElementActions(
                    onSelect = viewModel.elements::select,
                    onPlace = viewModel.elements::place,
                    onMove = viewModel.elements::move,
                    onResize = viewModel.elements::resize
                ),
                onRemove = viewModel.elements::remove,
                onArm = viewModel.elements::arm,
                onClearSelection = { viewModel.elements.select(null) },
                onAddCheckMark = { point -> viewModel.elements.addText(TextStampSpec.CHECK_MARK, TextStampKind.Check, point) },
                onOpenTextDialog = onOpenTextDialog,
                textPreview = viewModel::textPreview
            ),
            onPageAspectRatio = viewModel.elements::onPageAspectRatio,
            pageChanged = viewModel.elements::onPageChanged,
            onSave = viewModel::save,
            onCancelSave = viewModel::cancelSave,
            onCancel = viewModel::back,
            onSetPromoteOnSave = viewModel::setPromoteSignatureOnSave
        )
    }
}
