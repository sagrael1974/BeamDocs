package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.usecase.DetectSignatureFieldUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionResult
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.RenderSigningPageUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyError
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyResult
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureRequest
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureResult
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureUseCase
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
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
    private val renderSigningPageUseCase: RenderSigningPageUseCase,
    private val detectSignatureFieldUseCase: DetectSignatureFieldUseCase,
    private val selectSigningSignatureUseCase: SelectSigningSignatureUseCase,
    private val saveSignedCopyUseCase: SaveSignedCopyUseCase,
    private val savedSignatureRepository: SavedSignatureRepository,
    private val stringResourceProvider: StringResourceProvider,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val _uiState = MutableStateFlow(SignDocumentUiState())
    val uiState: StateFlow<SignDocumentUiState> = _uiState.asStateFlow()

    // The transient signature currently active this session, kept so the user can
    // opt to promote it to the saved default after signing. Not UI-rendered.
    private var activeTransient: SignatureItem? = null

    // In-flight signed-copy save, held so the user can cancel it.
    private var saveJob: Job? = null

    private val _events = Channel<SignDocumentEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // One-shot page scrolls the pager applies (OCR jump / "go to found field").
    private val _scrollToPage = Channel<Int>(Channel.BUFFERED)
    val scrollToPage = _scrollToPage.receiveAsFlow()

    // Survives configuration changes (ViewModel is retained) so OCR runs once.
    private var detectionStarted = false

    // The document and session key the current state was loaded for. Deliberately not
    // in SavedStateHandle: after process death the one-off signature is gone, so the
    // session has to load again.
    private var loadedSession: Pair<Long, String>? = null

    /**
     * Loads [documentId] for the session identified by [sessionKey]. The same session
     * composing again - an activity recreated by rotation - keeps the signature, its
     * placement and the keep-signature choice; only a new session starts clean.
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
            savedSignatureRepository.clearTransient()
            when (val result = loadSigningSessionUseCase(documentId)) {
                LoadSigningSessionResult.DocumentMissing -> {
                    _uiState.value = SignDocumentUiState(
                        isLoading = false,
                        errorMessage = stringResourceProvider.getString(R.string.signature_error_document)
                    )
                }
                is LoadSigningSessionResult.Success -> {
                    // Prefer page + placements that survived process death; otherwise
                    // seed from the freshly computed default (last page).
                    val lastIndex = (result.pageCount - 1).coerceAtLeast(0)
                    val entryPage = initialPageIndex?.coerceIn(0, lastIndex)
                    val restoredPage = entryPage
                        ?: savedStateHandle.get<Int>(KEY_PAGE_INDEX)?.coerceIn(0, lastIndex)
                    val restoredPlacements = savedStateHandle.get<HashMap<Int, SignaturePlacement>>(KEY_PLACEMENTS)
                    val restoredUserMoved = savedStateHandle.get<Boolean>(KEY_USER_MOVED) ?: false

                    val pageIndex = restoredPage ?: result.currentPageIndex
                    val placements: Map<Int, SignaturePlacement> =
                        restoredPlacements ?: mapOf(result.currentPageIndex to result.placement)

                    savedStateHandle[KEY_PAGE_INDEX] = pageIndex
                    savedStateHandle[KEY_PLACEMENTS] = HashMap(placements)
                    savedStateHandle[KEY_USER_MOVED] = restoredUserMoved

                    _uiState.value = SignDocumentUiState(
                        isLoading = false,
                        document = result.document,
                        signaturePreview = result.signaturePreview,
                        signaturePath = result.signaturePath,
                        signatureIsTransient = false,
                        hasSavedSignature = result.hasSavedSignature,
                        unavailableReason = result.unavailableReason,
                        pageCount = result.pageCount,
                        currentPageIndex = pageIndex,
                        placementByPage = placements,
                        userMovedSignature = restoredUserMoved,
                        foundSignatureField = result.foundSignatureField
                    )
                    // A saved default signature comes back with the session, so the
                    // seeded placement can already be sized against the assumed A4
                    // ratio — no visible resize once the real page reports in.
                    applyDefaultSizing()

                    // "Sign where you are" (v2.3): when the host provides the page
                    // the user is viewing, signing stays there — no forced jump to
                    // the contract's last page; paging reaches the others (the
                    // last-page hint was removed 2026-09-14). Standalone entry (no
                    // entryPage) still defaults to the last page via the use case.

                    if (result.unavailableReason == null && !detectionStarted) {
                        detectionStarted = true
                        detectSignatureField(result.document.id, result.pageCount)
                    }
                }
            }
        }
    }

    /** Renders a page bitmap on demand for the pager; not held in UI state. */
    suspend fun renderPage(pageIndex: Int): Bitmap? {
        val documentId = _uiState.value.document?.id ?: return null
        return renderSigningPageUseCase(documentId, pageIndex)
    }

    fun onPageChanged(pageIndex: Int) {
        val state = _uiState.value
        if (pageIndex == state.currentPageIndex || pageIndex !in 0 until state.pageCount) return
        savedStateHandle[KEY_PAGE_INDEX] = pageIndex
        _uiState.value = state.copy(currentPageIndex = pageIndex)
        // The new page may carry a placement seeded before a signature existed, and
        // onPageAspectRatio stays silent when the ratio happens to be unchanged.
        applyDefaultSizing()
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

    fun updatePlacement(placement: SignaturePlacement) {
        val updated = SigningPlacementReducer.place(_uiState.value, placement)
        savedStateHandle[KEY_PLACEMENTS] = HashMap(updated.placementByPage)
        savedStateHandle[KEY_USER_MOVED] = true
        _uiState.value = updated
    }

    /** Records the rendered page's aspect ratio so sheet controls can clamp vertically. */
    fun onPageAspectRatio(ratio: Float) {
        if (!ratio.isFinite() || ratio <= 0f) return
        val state = _uiState.value
        if (state.currentPageAspectRatio == ratio) return
        _uiState.value = state.copy(currentPageAspectRatio = ratio)
        applyDefaultSizing()
    }

    private fun applyDefaultSizing() {
        val resized = SigningPlacementReducer.applyDefaultSizing(_uiState.value) ?: return
        savedStateHandle[KEY_PLACEMENTS] = HashMap(resized.placementByPage)
        _uiState.value = resized
    }

    /** Precise 1%-of-page move (accessibility action or visible control). */
    fun moveSignature(direction: SignatureNudgeDirection) {
        SigningPlacementReducer.nudge(_uiState.value, direction)?.let(::updatePlacement)
    }

    /** Precise resize by a page-width fraction (positive grows, negative shrinks). */
    fun resizeSignature(deltaWidthPercent: Float) {
        SigningPlacementReducer.resize(_uiState.value, deltaWidthPercent)?.let(::updatePlacement)
    }

    /** User tapped the opt-in action to jump to the detected field. */
    fun goToFoundField() {
        _uiState.value.pendingFieldSuggestion?.let(::applyFieldSuggestion)
    }

    fun saveSignedCopy() {
        val state = _uiState.value
        if (state.isSaving || state.saveCompleted) return
        val document = state.document ?: return
        if (state.signaturePreview == null) return

        saveJob = viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true)
            try {
                when (val result = saveSignedCopyUseCase(document.id, state.currentPlacement, state.signaturePath)) {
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
            val state = _uiState.value
            if (state.userMovedSignature) {
                // Don't steal control — offer it instead.
                _uiState.value = state.copy(pendingFieldSuggestion = suggestion)
            } else {
                applyFieldSuggestion(suggestion)
            }
        }
    }

    private fun applyFieldSuggestion(suggestion: SignatureFieldSuggestion) {
        val updated = SigningPlacementReducer.applyFieldSuggestion(_uiState.value, suggestion)
        savedStateHandle[KEY_PLACEMENTS] = HashMap(updated.placementByPage)
        savedStateHandle[KEY_PAGE_INDEX] = suggestion.pageIndex
        _uiState.value = updated
        _scrollToPage.trySend(suggestion.pageIndex)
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
                    _uiState.value = _uiState.value.copy(
                        signaturePreview = result.preview,
                        signaturePath = result.signature.ref,
                        signatureIsTransient = result.isTransient
                    )
                    // The signature's aspect ratio is what drives the default size, so
                    // an untouched placement is re-sized for the signature just chosen.
                    applyDefaultSizing()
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
        _uiState.value = _uiState.value.copy(
            signaturePath = promoted.ref,
            signatureIsTransient = false,
            hasSavedSignature = true,
            promoteSignatureOnSave = false
        )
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

    private companion object {
        const val KEY_PAGE_INDEX = "sign_current_page_index"
        const val KEY_PLACEMENTS = "sign_placement_by_page"
        const val KEY_USER_MOVED = "sign_user_moved"
    }
}
