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
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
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

    fun load(documentId: Long, initialPageIndex: Int? = null) {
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
                    // the contract's last page. Multi-page docs surface a discreet
                    // "sign on last page?" hint instead. Standalone entry (no
                    // entryPage) still defaults to the last page via the use case.

                    if (result.unavailableReason == null && !detectionStarted) {
                        detectionStarted = true
                        detectSignatureField(result.document.fileUri, result.pageCount)
                    }
                }
            }
        }
    }

    /** Renders a page bitmap on demand for the pager; not held in UI state. */
    suspend fun renderPage(pageIndex: Int): Bitmap? {
        val path = _uiState.value.document?.fileUri ?: return null
        return renderSigningPageUseCase(path, pageIndex)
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
        val state = _uiState.value
        // Every user-driven path — drag, pinch, corner handle, nudge, precise resize —
        // funnels through here, so the safe margin and the height cap are applied once,
        // centrally, instead of in each gesture's pixel maths.
        val normalized = state.clampToPage(
            placement.copy(pageIndex = state.currentPageIndex, isUserPositioned = true)
        )
        val updated = state.placementByPage + (state.currentPageIndex to normalized)
        savedStateHandle[KEY_PLACEMENTS] = HashMap(updated)
        savedStateHandle[KEY_USER_MOVED] = true
        _uiState.value = state.copy(placementByPage = updated, userMovedSignature = true)
    }

    /** Records the rendered page's aspect ratio so sheet controls can clamp vertically. */
    fun onPageAspectRatio(ratio: Float) {
        if (!ratio.isFinite() || ratio <= 0f) return
        val state = _uiState.value
        if (state.currentPageAspectRatio == ratio) return
        _uiState.value = state.copy(currentPageAspectRatio = ratio)
        applyDefaultSizing()
    }

    /**
     * Re-sizes the current page's stored placement to the height-aware default. The
     * default cannot be computed at load time — the page aspect ratio arrives with the
     * first rendered page and the signature bitmap only when one is chosen — so it runs
     * whenever either lands. Placements marked [SignaturePlacement.isUserPositioned]
     * are left alone.
     */
    private fun applyDefaultSizing() {
        val state = _uiState.value
        val signature = state.signaturePreview ?: return
        val stored = state.placementByPage[state.currentPageIndex] ?: return
        if (stored.isUserPositioned) return

        val resized = state.clampToPage(
            stored.copy(
                widthPercent = SignatureScalePolicy.defaultWidthPercent(
                    signatureAspectRatio = signature.width.toFloat() / signature.height,
                    pageAspectRatio = state.currentPageAspectRatio
                )
            )
        )
        if (resized == stored) return

        val updated = state.placementByPage + (state.currentPageIndex to resized)
        savedStateHandle[KEY_PLACEMENTS] = HashMap(updated)
        _uiState.value = state.copy(placementByPage = updated)
    }

    /** Clamp against the page currently shown, using the active signature's aspect ratio. */
    private fun SignDocumentUiState.clampToPage(placement: SignaturePlacement): SignaturePlacement {
        val signature = signaturePreview
            ?: return placement.copy(widthPercent = SignatureScalePolicy.clampWidth(placement.widthPercent))
        return SignatureScalePolicy.clampPlacement(
            placement = placement,
            signatureAspectRatio = signature.width.toFloat() / signature.height,
            pageAspectRatio = currentPageAspectRatio
        )
    }

    /** Precise 1%-of-page move (accessibility action or visible control). */
    fun moveSignature(direction: SignatureNudgeDirection) {
        val state = _uiState.value
        val signature = state.signaturePreview ?: return
        updatePlacement(
            SignatureScalePolicy.nudgePlacement(
                placement = state.currentPlacement,
                direction = direction,
                signatureAspectRatio = signature.width.toFloat() / signature.height,
                pageAspectRatio = state.currentPageAspectRatio,
                stepPercent = SignatureScalePolicy.MOVE_STEP_PERCENT
            )
        )
    }

    /** Precise resize by a page-width fraction (positive grows, negative shrinks). */
    fun resizeSignature(deltaWidthPercent: Float) {
        val state = _uiState.value
        val signature = state.signaturePreview ?: return
        updatePlacement(
            SignatureScalePolicy.resizePlacement(
                placement = state.currentPlacement,
                deltaWidthPercent = deltaWidthPercent,
                signatureAspectRatio = signature.width.toFloat() / signature.height,
                pageAspectRatio = state.currentPageAspectRatio
            )
        )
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

    private fun detectSignatureField(pdfPath: String, pageCount: Int) {
        viewModelScope.launch {
            val suggestion = detectSignatureFieldUseCase(pdfPath, pageCount) ?: return@launch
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
        val state = _uiState.value
        val signature = state.signaturePreview
        val placement = SignaturePlacement(
            pageIndex = suggestion.pageIndex,
            xPercent = suggestion.xPercent,
            yPercent = suggestion.yPercent,
            // Width is bounded (a tall signature must not blow past the height cap even
            // in a detected field) but the position is taken verbatim: the field is
            // where the document says to sign, and the safe margin must not nudge the
            // signature off a line that legitimately sits close to the page edge.
            widthPercent = if (signature != null) {
                SignatureScalePolicy.clampWidthForPage(
                    widthPercent = suggestion.widthPercent,
                    signatureAspectRatio = signature.width.toFloat() / signature.height,
                    pageAspectRatio = state.currentPageAspectRatio
                )
            } else {
                SignatureScalePolicy.clampWidth(suggestion.widthPercent)
            },
            // Detected geometry is a deliberate placement — the height-aware default
            // must not size it back to a generic width.
            isUserPositioned = true
        )
        val updated = state.placementByPage + (suggestion.pageIndex to placement)
        savedStateHandle[KEY_PLACEMENTS] = HashMap(updated)
        savedStateHandle[KEY_PAGE_INDEX] = suggestion.pageIndex
        _uiState.value = state.copy(
            currentPageIndex = suggestion.pageIndex,
            placementByPage = updated,
            foundSignatureField = true,
            pendingFieldSuggestion = null
        )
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
