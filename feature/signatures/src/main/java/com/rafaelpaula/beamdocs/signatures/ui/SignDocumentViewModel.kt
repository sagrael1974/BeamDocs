package com.rafaelpaula.beamdocs.signatures.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionResult
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyError
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyResult
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureRequest
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureResult
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SignDocumentViewModel @Inject constructor(
    private val loadSigningSessionUseCase: LoadSigningSessionUseCase,
    private val selectSigningSignatureUseCase: SelectSigningSignatureUseCase,
    private val saveSignedCopyUseCase: SaveSignedCopyUseCase,
    private val stringResourceProvider: StringResourceProvider
) : ViewModel() {
    private val _uiState = MutableStateFlow(SignDocumentUiState())
    val uiState: StateFlow<SignDocumentUiState> = _uiState.asStateFlow()

    private val _events = Channel<SignDocumentEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun load(documentId: Long) {
        viewModelScope.launch {
            _uiState.value = SignDocumentUiState(isLoading = true)
            _uiState.value = when (val result = loadSigningSessionUseCase(documentId)) {
                LoadSigningSessionResult.DocumentMissing -> {
                    SignDocumentUiState(
                        isLoading = false,
                        errorMessage = stringResourceProvider.getString(R.string.signature_error_document)
                    )
                }
                is LoadSigningSessionResult.Success -> {
                    SignDocumentUiState(
                        isLoading = false,
                        document = result.document,
                        pagePreview = result.pagePreview,
                        signaturePreview = result.signaturePreview,
                        hasSavedSignature = result.hasSavedSignature,
                        previewUnavailable = result.previewUnavailable,
                        placement = result.placement,
                        foundSignatureField = result.foundSignatureField
                    )
                }
            }
        }
    }

    fun saveSignatureFromImage(uri: OperationalUri) {
        viewModelScope.launch {
            selectSignature(SelectSigningSignatureRequest.Image(uri))
        }
    }

    fun saveSignatureFromPdf(uri: OperationalUri) {
        viewModelScope.launch {
            selectSignature(SelectSigningSignatureRequest.Pdf(uri))
        }
    }

    fun useSavedSignature() {
        viewModelScope.launch {
            selectSignature(SelectSigningSignatureRequest.Saved)
        }
    }

    fun updatePlacement(placement: SignaturePlacement) {
        _uiState.value = _uiState.value.copy(placement = placement)
    }

    fun saveSignedCopy() {
        val state = _uiState.value
        if (state.isSaving) return
        val document = state.document ?: return
        if (state.signaturePreview == null) return

        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true)
            when (val result = saveSignedCopyUseCase(document.id, state.placement)) {
                is SaveSignedCopyResult.Failure -> {
                    _uiState.value = _uiState.value.copy(isSaving = false)
                    if (result.error == SaveSignedCopyError.LimitReached) {
                        _events.send(SignDocumentEvent.NavigateToCapacityPaywall)
                    } else {
                        _events.send(SignDocumentEvent.ShowError(result.error.message()))
                    }
                }
                is SaveSignedCopyResult.Success -> {
                    _uiState.value = _uiState.value.copy(isSaving = false)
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
        }
    }

    fun back() {
        _events.trySend(SignDocumentEvent.NavigateBack)
    }

    private suspend fun selectSignature(request: SelectSigningSignatureRequest) {
        when (val result = selectSigningSignatureUseCase(request)) {
            SelectSigningSignatureResult.Missing -> {
                _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.signature_error_save)))
            }
            is SelectSigningSignatureResult.Selected -> {
                _uiState.value = _uiState.value.copy(
                    signaturePreview = result.preview,
                    hasSavedSignature = true
                )
            }
        }
    }

    private fun SaveSignedCopyError.message(): String {
        val resId = when (this) {
            SaveSignedCopyError.TooLarge -> R.string.error_pdf_too_large
            SaveSignedCopyError.TooManyPages -> R.string.error_signing_too_many_pages
            SaveSignedCopyError.UnreadablePdf -> R.string.error_pdf_unreadable
            SaveSignedCopyError.InvalidPlacement,
            SaveSignedCopyError.DocumentMissing,
            SaveSignedCopyError.SignatureMissing,
            SaveSignedCopyError.LimitReached,
            SaveSignedCopyError.SaveFailed -> R.string.signature_error_save
        }
        return stringResourceProvider.getString(resId)
    }
}
