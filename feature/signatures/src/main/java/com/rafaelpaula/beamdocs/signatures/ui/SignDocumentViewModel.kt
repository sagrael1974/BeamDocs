package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.usecase.DetectSignatureFieldUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionResult
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyError
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyResult
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureRequest
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureResult
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.TextStampImageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SignDocumentViewModel @Inject constructor(
    private val loadSigningSessionUseCase: LoadSigningSessionUseCase,
    private val detectSignatureFieldUseCase: DetectSignatureFieldUseCase,
    private val selectSigningSignatureUseCase: SelectSigningSignatureUseCase,
    private val saveSignedCopyUseCase: SaveSignedCopyUseCase,
    private val savedSignatureRepository: SavedSignatureRepository,
    private val stringResourceProvider: StringResourceProvider,
    private val textStampImages: TextStampImageUseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(SignDocumentUiState())
    val uiState: StateFlow<SignDocumentUiState> = _uiState.asStateFlow()

    /** Everything done to the elements on the page; the session binds the surface to it. */
    internal val elements = SigningElementCommands(_uiState, textStampImages::aspectRatio)

    // The transient signature currently active this session, kept so the user can
    // opt to promote it to the saved default after signing. Not UI-rendered.
    private var activeTransient: SignatureItem? = null

    // In-flight signed-copy save, held so the user can cancel it.
    private var saveJob: Job? = null

    private val _events = Channel<SignDocumentEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // Survives configuration changes (ViewModel is retained) so OCR runs once.
    private var detectionStarted = false

    // The detected signature field, once OCR found one. Applied to a signature that nobody
    // positioned when it sits on the field's page - now, or when it is placed later.
    private var fieldSuggestion: SignatureFieldSuggestion? = null

    // The document and session key the current state was loaded for. Deliberately not
    // in SavedStateHandle: unsaved edits are memory-only, so after process death the
    // session has to load again.
    private var loadedSession: Pair<Long, String>? = null

    /**
     * Loads [documentId] for the session identified by [sessionKey]. The same session
     * composing again - an activity recreated by rotation - keeps the elements and the
     * keep-signature choice; only a new session starts clean.
     */
    fun load(documentId: Long, sessionKey: String, initialPageIndex: Int? = null) {
        val session = documentId to sessionKey
        if (loadedSession == session) return
        loadedSession = session
        viewModelScope.launch {
            _uiState.value = SignDocumentUiState(isLoading = true)
            // Entering the screen starts from a clean slate: drop any transient left
            // by a prior session so a one-off signature never lingers or gets reused.
            activeTransient = null
            fieldSuggestion = null
            savedSignatureRepository.clearTransient()
            when (val result = loadSigningSessionUseCase(documentId)) {
                LoadSigningSessionResult.DocumentMissing -> {
                    _uiState.value = SignDocumentUiState(
                        isLoading = false,
                        errorMessage = stringResourceProvider.getString(R.string.signature_error_document)
                    )
                }
                is LoadSigningSessionResult.Success -> {
                    // "Sign where you are" (v2.3): the host provides the page the
                    // user is viewing and signing stays there — no forced jump to
                    // the contract's last page; paging reaches the others (the
                    // last-page hint was removed 2026-09-14). Without an entry page
                    // the use case's default, the last page, applies.
                    val lastPage = (result.pageCount - 1).coerceAtLeast(0)
                    val loaded = SignDocumentUiState(
                        isLoading = false,
                        document = result.document,
                        hasSavedSignature = result.hasSavedSignature,
                        unavailableReason = result.unavailableReason,
                        pageCount = result.pageCount,
                        currentPageIndex = initialPageIndex?.coerceIn(0, lastPage) ?: result.currentPageIndex
                    )
                    // A saved default signature comes back with the session and is put on the
                    // entry page, sized against the assumed A4 ratio until the page reports in.
                    val ink = result.signaturePreview
                    val ref = result.signaturePath
                    _uiState.value = if (ink != null && ref != null) {
                        SignatureElementReducer.putSignature(loaded, ink, ref, isTransient = false)
                    } else {
                        loaded
                    }

                    if (result.unavailableReason == null && !detectionStarted) {
                        detectionStarted = true
                        detectSignatureField(result.document.id, result.pageCount)
                    }
                }
            }
        }
    }

    fun saveSignatureFromImage(uri: OperationalUri) {
        viewModelScope.launch {
            selectSignature(SelectSigningSignatureRequest.Image(uri), showImporting = true)
        }
    }

    fun saveSignatureFromPdf(uri: OperationalUri) {
        viewModelScope.launch {
            selectSignature(SelectSigningSignatureRequest.Pdf(uri), showImporting = true)
        }
    }

    fun useSavedSignature() {
        viewModelScope.launch {
            // Loading the already-processed default is near-instant, so no spinner.
            selectSignature(SelectSigningSignatureRequest.Saved)
        }
    }

    fun useDrawnSignature(signature: DrawnSignature) {
        viewModelScope.launch {
            selectSignature(SelectSigningSignatureRequest.Drawn(signature), showImporting = true)
        }
    }

    /** The image a text element shows, rendered by the save's own renderer off the main thread. */
    suspend fun textPreview(text: String): Bitmap? = textStampImages.preview(text)

    fun saveSignedCopy() {
        val state = _uiState.value
        if (state.isSaving || state.saveCompleted) return
        val document = state.document ?: return
        // The legacy signed-copy save needs exactly one signature.
        if (!state.hasSignature) return

        saveJob = viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true)
            try {
                // Bottom to top, in stacking order; the use case refuses a list without exactly
                // one signature.
                val stamps = state.elements.map { it.toPlacedStamp() }
                when (val result = saveSignedCopyUseCase(document.id, stamps)) {
                    is SaveSignedCopyResult.Failure -> {
                        _uiState.value = _uiState.value.copy(isSaving = false)
                        if (result.error == SaveSignedCopyError.LimitReached) {
                            _events.send(SignDocumentEvent.NavigateToCapacityPaywall)
                        } else {
                            _events.send(SignDocumentEvent.ShowError(result.error.message()))
                        }
                    }
                    is SaveSignedCopyResult.Success -> {
                        // Placement-phase opt-in: keep the one-off as the saved default.
                        // Best-effort — a promote failure must not fail the signed copy.
                        if (_uiState.value.promoteSignatureOnSave) {
                            promoteActiveTransient()
                        }
                        _uiState.value = _uiState.value.copy(isSaving = false, saveCompleted = true)
                        if (result.document != null) {
                            _events.send(SignDocumentEvent.SignedCopyReady(result.document))
                        } else {
                            _events.send(
                                SignDocumentEvent.ShowSuccess(
                                    stringResourceProvider.getString(R.string.signature_signed_copy_success)
                                )
                            )
                        }
                    }
                }
            } finally {
                // Clears the spinner on cancellation too (the signing use case cooperates
                // via ensureActive() in the raster loop). Success/failure already reset it.
                if (_uiState.value.isSaving) _uiState.value = _uiState.value.copy(isSaving = false)
            }
        }
    }

    /** Cancels an in-flight save; the finally block above clears the saving state. */
    fun cancelSave() {
        saveJob?.cancel()
    }

    fun back() {
        _events.trySend(SignDocumentEvent.NavigateBack)
    }

    private fun detectSignatureField(documentId: Long, pageCount: Int) {
        viewModelScope.launch {
            val suggestion = detectSignatureFieldUseCase(documentId, pageCount) ?: return@launch
            fieldSuggestion = suggestion
            // Never steals control from a signature the user already moved.
            elements.update { SignatureElementReducer.applyFieldSuggestion(it, suggestion) }
        }
    }

    private suspend fun selectSignature(
        request: SelectSigningSignatureRequest,
        showImporting: Boolean = false
    ) {
        if (showImporting) _uiState.value = _uiState.value.copy(isImportingSignature = true)
        try {
            when (val result = selectSigningSignatureUseCase(request)) {
                SelectSigningSignatureResult.Missing -> {
                    _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.signature_error_save)))
                }
                is SelectSigningSignatureResult.Selected -> {
                    // A one-off scan/photo is transient: it becomes the active signature to
                    // stamp but does NOT touch the saved default. "Use saved" is not transient.
                    activeTransient = if (result.isTransient) result.signature else null
                    // The signature's aspect ratio is what drives the default size, so an
                    // untouched signature is re-sized for the ink just chosen; a new one
                    // lands on a detected field when that field is on its page.
                    val placed = SignatureElementReducer.putSignature(
                        _uiState.value, result.preview, result.signature.ref, result.isTransient
                    )
                    _uiState.value = fieldSuggestion
                        ?.let { SignatureElementReducer.applyFieldSuggestion(placed, it) }
                        ?: placed
                }
            }
        } finally {
            if (showImporting) _uiState.value = _uiState.value.copy(isImportingSignature = false)
        }
    }

    /**
     * Placement-phase opt-in (the "keep this signature" checkbox): remember whether the
     * active one-off should become the saved default when the copy is saved. Ignored
     * unless a promotable transient is active.
     */
    fun setPromoteSignatureOnSave(enabled: Boolean) {
        val state = _uiState.value
        if (state.promoteSignatureOnSave == enabled) return
        // Only a promotable transient can be promoted; drop stale checks otherwise.
        if (enabled && !state.canPromoteSignature) return
        _uiState.value = state.copy(promoteSignatureOnSave = enabled)
    }

    /**
     * Promotes the active one-off signature to the saved default, in-line with the save.
     * Returns quietly on no transient / repo failure — the signed copy is the primary
     * outcome and must not be blocked by a failed promote.
     */
    private suspend fun promoteActiveTransient() {
        val transient = activeTransient ?: return
        val promoted = savedSignatureRepository.promoteToDefault(transient) ?: return
        activeTransient = null
        val state = _uiState.value
        val relinked = state.signaturePreview
            ?.let { ink -> SignatureElementReducer.putSignature(state, ink, promoted.ref, isTransient = false) }
            ?: state.copy(signaturePath = promoted.ref, signatureIsTransient = false)
        _uiState.value = relinked.copy(hasSavedSignature = true, promoteSignatureOnSave = false)
    }

    private fun SaveSignedCopyError.message(): String {
        val resId = when (this) {
            SaveSignedCopyError.TooLarge -> R.string.error_pdf_too_large
            SaveSignedCopyError.TooManyPages -> R.string.error_signing_too_many_pages
            SaveSignedCopyError.UnreadablePdf -> R.string.error_pdf_unreadable
            SaveSignedCopyError.InvalidPlacement -> R.string.signature_error_invalid_page
            SaveSignedCopyError.DocumentMissing,
            SaveSignedCopyError.SignatureMissing,
            SaveSignedCopyError.LimitReached,
            SaveSignedCopyError.SaveFailed -> R.string.signature_error_save
        }
        return stringResourceProvider.getString(resId)
    }
}
