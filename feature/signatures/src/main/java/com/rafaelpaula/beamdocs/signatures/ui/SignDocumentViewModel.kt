package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.BitmapFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SignDocumentViewModel @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val signatureRepository: SavedSignatureRepository,
    private val pdfSigningRepository: PdfSigningRepository,
    private val documentStore: SecureDocumentStore,
    private val stringResourceProvider: StringResourceProvider
) : ViewModel() {
    private val _uiState = MutableStateFlow(SignDocumentUiState())
    val uiState: StateFlow<SignDocumentUiState> = _uiState.asStateFlow()

    private val _events = Channel<SignDocumentEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun load(documentId: Long) {
        viewModelScope.launch {
            _uiState.value = SignDocumentUiState(isLoading = true)
            val document = documentsRepository.getDocument(documentId)
            if (document == null) {
                _uiState.value = SignDocumentUiState(
                    isLoading = false,
                    errorMessage = stringResourceProvider.getString(R.string.signature_error_document)
                )
                return@launch
            }

            val pagePreview = pdfSigningRepository.renderFirstPage(document.fileUri)
            val pagePreviewBitmap = pagePreview?.decodeBitmap()
            val signature = signatureRepository.getDefaultSignature()
            val signaturePreview = signature?.filePath?.let { BitmapFactory.decodeFile(it) }
            val suggestion = pagePreview?.let { pdfSigningRepository.findSignatureField(it) }
            val placement = suggestion?.let {
                SignaturePlacement(
                    xPercent = it.xPercent,
                    yPercent = it.yPercent,
                    widthPercent = it.widthPercent
                )
            } ?: SignDocumentUiState().placement

            _uiState.value = SignDocumentUiState(
                isLoading = false,
                document = document,
                pagePreview = pagePreviewBitmap,
                signaturePreview = signaturePreview,
                signaturePath = signature?.filePath,
                hasSavedSignature = signature != null,
                previewUnavailable = pagePreview == null,
                placement = placement,
                foundSignatureField = suggestion != null
            )
        }
    }

    fun saveSignatureFromImage(uri: OperationalUri) {
        viewModelScope.launch {
            val saved = signatureRepository.saveSignatureFromImage(uri)
            if (saved == null) {
                _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.signature_error_save)))
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                signaturePath = saved.filePath,
                signaturePreview = BitmapFactory.decodeFile(saved.filePath),
                hasSavedSignature = true
            )
        }
    }

    fun saveSignatureFromPdf(uri: OperationalUri) {
        viewModelScope.launch {
            val saved = signatureRepository.saveSignatureFromPdf(uri)
            if (saved == null) {
                _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.signature_error_save)))
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                signaturePath = saved.filePath,
                signaturePreview = BitmapFactory.decodeFile(saved.filePath),
                hasSavedSignature = true
            )
        }
    }

    fun useSavedSignature() {
        viewModelScope.launch {
            val savedSignature = signatureRepository.getDefaultSignature()
            if (savedSignature == null) {
                _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.signature_error_save)))
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                signaturePath = savedSignature.filePath,
                signaturePreview = BitmapFactory.decodeFile(savedSignature.filePath),
                hasSavedSignature = true
            )
        }
    }

    fun updatePlacement(placement: SignaturePlacement) {
        _uiState.value = _uiState.value.copy(placement = placement)
    }

    fun saveSignedCopy() {
        val state = _uiState.value
        if (state.isSaving) return
        val document = state.document ?: return
        val signaturePath = state.signaturePath ?: return
        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true)
            val result = when (val outcome = pdfSigningRepository.createSignedCopy(document, signaturePath, state.placement)) {
                is SignedPdfOutcome.Success -> outcome.result
                SignedPdfOutcome.SignatureMissing -> {
                    _uiState.value = _uiState.value.copy(isSaving = false)
                    _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.signature_error_save)))
                    return@launch
                }
                SignedPdfOutcome.TooLarge -> {
                    _uiState.value = _uiState.value.copy(isSaving = false)
                    _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.error_pdf_too_large)))
                    return@launch
                }
                SignedPdfOutcome.TooManyPages -> {
                    _uiState.value = _uiState.value.copy(isSaving = false)
                    _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.error_pdf_too_many_pages)))
                    return@launch
                }
                SignedPdfOutcome.UnreadablePdf -> {
                    _uiState.value = _uiState.value.copy(isSaving = false)
                    _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.error_pdf_unreadable)))
                    return@launch
                }
            }
            val thumbnail = documentStore.generateThumbnail(result.filePath)
            val securePath = documentStore.securePdf(result.filePath)
            if (securePath == null) {
                documentStore.deleteArtifact(result.filePath)
                thumbnail?.let(documentStore::deleteArtifact)
                _uiState.value = _uiState.value.copy(isSaving = false)
                _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.signature_error_save)))
                return@launch
            }
            val newId = try {
                documentsRepository.saveSignedCopy(
                    sourceDocumentId = document.id,
                    fileName = result.fileName,
                    fileUri = securePath,
                    thumbnailUri = thumbnail,
                    pageCount = result.pageCount
                )
            } catch (e: Exception) {
                documentStore.deleteArtifact(securePath)
                thumbnail?.let(documentStore::deleteArtifact)
                _uiState.value = _uiState.value.copy(isSaving = false)
                _events.send(SignDocumentEvent.ShowError(stringResourceProvider.getString(R.string.signature_error_save)))
                return@launch
            }

            // Cleanup: original no longer needs signature
            documentsRepository.updateRequiresSignature(document.id, false)

            val signedDocument = documentsRepository.getDocument(newId)
            _uiState.value = _uiState.value.copy(isSaving = false)
            if (signedDocument != null) {
                _events.send(SignDocumentEvent.SignedCopyReady(signedDocument))
            } else {
                _events.send(SignDocumentEvent.ShowSuccess(stringResourceProvider.getString(R.string.signature_signed_copy_success)))
            }
        }
    }

    fun back() {
        _events.trySend(SignDocumentEvent.NavigateBack)
    }

    private fun SignaturePagePreview.decodeBitmap() =
        BitmapFactory.decodeByteArray(pngBytes, 0, sizeBytes)
}
