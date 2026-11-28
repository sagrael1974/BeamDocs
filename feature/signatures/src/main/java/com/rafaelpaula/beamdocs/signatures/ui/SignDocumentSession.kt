package com.rafaelpaula.beamdocs.signatures.ui


import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.launch.launchOrNoHandler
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
    internal val exit: SigningExitActions,
    val onCancel: () -> Unit,
    val onSetPromoteOnSave: (Boolean) -> Unit,
    // Where the selected element is on the screen, for its toolbar; it outlives this object.
    internal val selectionAnchor: SigningSelectionAnchor,
    // What the page shows: [state] with the open text field applied, so typing is seen in place.
    internal val shown: SignDocumentUiState = state
) : InPlaceSigningSession {
    override val isLoading: Boolean get() = state.isLoading

    val hasSignature: Boolean get() = state.hasSignature

    override val isUnavailable: Boolean get() = state.unavailableReason != null

    override val canSave: Boolean get() = state.canSave

    override val isSaving: Boolean get() = state.isSaving

    override val canAddElement: Boolean
        get() = !state.isLoading && !isUnavailable && state.opened != null &&
            !state.isSaving && !state.saveCompleted && state.canAddElement && state.textDraft == null

    override val isEditingText: Boolean get() = state.textDraft != null

    override val editingBounds: Rect? get() = SigningTextDraftReducer.editingBounds(state, shown)

    override fun onPageChanged(pageIndex: Int) = pageChanged(pageIndex)

    override val armedTool: SigningAddKind? get() = state.armedTool

    override fun armTool(kind: SigningAddKind) {
        if (state.armedTool == kind || canAddElement) elements.onArm(kind)
    }

    /**
     * A tap on the page outside every element. While a new text is typed it moves where the text
     * goes; with a tool armed it adds there - a check mark at once, text and dates through the
     * keyboard field, which keeps the point - otherwise it clears the selection.
     */
    internal fun onPageTap(point: PagePoint) {
        val draft = state.textDraft
        if (draft != null) {
            if (draft.target is SigningTextDraft.Target.New) elements.textDraft.onMove(point)
            return
        }
        val armed = state.armedTool
        if (armed == null || !canAddElement) {
            elements.onClearSelection()
            return
        }
        when (armed) {
            SigningAddKind.Text -> elements.textDraft.onOpen(StampTextRequest.AddText(point))
            SigningAddKind.Date -> elements.textDraft.onOpen(StampTextRequest.AddDate(point))
            SigningAddKind.CheckMark -> elements.onAddCheckMark(point)
        }
    }

    override fun save() = onSave()

    // Leaves with nothing to lose, asks first with unsaved changes or typed text, and aborts a
    // save in flight instead of leaving. The decision is [SigningExitReducer]'s.
    override fun close() = exit.onClose()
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
    val textDraft: SigningTextDraftActions,
    val textPreview: suspend (String) -> Bitmap?
)

/**
 * Binds [viewModel] into a [SignDocumentSession], including the scan and photo-picker
 * launchers the signature sources need.
 *
 * Drawing is the one source the session cannot own: the dialog is host chrome, so the
 * host raises it through [onDrawSignature] and feeds the result back to the ViewModel.
 * Loading the document, collecting events and showing dialogs stay with the host.
 *
 * [onNoImagePicker] runs when no app on the device can pick a photo; the source sheet is already
 * closed by then (`SignatureSourceSheetContent` reports the choice first).
 */
@Composable
internal fun rememberSignDocumentSession(
    viewModel: SignDocumentViewModel,
    onDrawSignature: () -> Unit,
    onNoImagePicker: () -> Unit
): SignDocumentSession {
    val context = LocalContext.current
    // A date starts from today in the app language's format.
    val locale = LocalConfiguration.current.locales[0]
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scannerClient = remember { ScannerClient(ScannerOptionsFactory()) }
    val selectionAnchor = remember { SigningSelectionAnchor() }

    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        when (val scanResult = scannerClient.parseResult(result.resultCode, result.data)) {
            is ScannerResult.PdfReady -> viewModel.saveSignatureFromPdf(scanResult.output)
            else -> Unit
        }
    }
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.saveSignatureFromImage(OperationalUri.from(uri))
    }
    // The session below is remembered per state, so a click reads the latest callback.
    val currentOnNoImagePicker by rememberUpdatedState(onNoImagePicker)

    return remember(state, locale) {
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
            onPickSignature = {
                launchOrNoHandler(
                    launch = { imageLauncher.launch("image/*") },
                    onNoHandler = { currentOnNoImagePicker() }
                )
            },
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
                textDraft = SigningTextDraftActions(
                    onOpen = { request ->
                        viewModel.elements.openDraft(request) {
                            viewModel.todayStamp(locale)
                        }
                    },
                    onTextChange = viewModel.elements::typeDraft,
                    onMove = viewModel.elements::moveDraft,
                    onApply = viewModel.elements::applyDraft,
                    onCancel = viewModel.elements::cancelDraft
                ),
                textPreview = viewModel::textPreview
            ),
            onPageAspectRatio = viewModel.elements::onPageAspectRatio,
            pageChanged = viewModel.elements::onPageChanged,
            onSave = viewModel::save,
            exit = SigningExitActions(
                onClose = viewModel::requestExit,
                onSave = viewModel::saveAndExit,
                onDiscard = viewModel::discardAndExit,
                onKeepEditing = viewModel::keepEditing
            ),
            onCancel = viewModel::back,
            onSetPromoteOnSave = viewModel::setPromoteSignatureOnSave,
            selectionAnchor = selectionAnchor,
            shown = viewModel.elements.shown(state)
        )
    }
}
