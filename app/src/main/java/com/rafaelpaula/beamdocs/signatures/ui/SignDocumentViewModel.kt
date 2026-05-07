package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.signatures.data.PdfSigningRepository
import com.rafaelpaula.beamdocs.signatures.data.SignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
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
    private val signatureRepository: SignatureRepository,
    private val pdfSigningRepository: PdfSigningRepository,
    private val pdfFileManager: PdfFileManager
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
                _uiState.value = SignDocumentUiState(isLoading = false, errorMessage = "Document unavailable")
                return@launch
            }

            val pagePreview = pdfSigningRepository.renderFirstPage(document.fileUri)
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
                pagePreview = pagePreview,
                signaturePreview = signaturePreview,
                signaturePath = signature?.filePath,
                placement = placement,
                foundSignatureField = suggestion != null
            )
        }
    }

    fun saveSignatureFromImage(uri: Uri) {
        viewModelScope.launch {
            val saved = signatureRepository.saveSignatureFromImage(uri)
            if (saved == null) {
                _events.send(SignDocumentEvent.ShowError("Could not save signature."))
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                signaturePath = saved.filePath,
                signaturePreview = BitmapFactory.decodeFile(saved.filePath)
            )
        }
    }

    fun saveSignatureFromPdf(uri: Uri) {
        viewModelScope.launch {
            val saved = signatureRepository.saveSignatureFromPdf(uri)
            if (saved == null) {
                _events.send(SignDocumentEvent.ShowError("Could not save signature."))
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                signaturePath = saved.filePath,
                signaturePreview = BitmapFactory.decodeFile(saved.filePath)
            )
        }
    }

    fun updatePlacement(placement: SignaturePlacement) {
        _uiState.value = _uiState.value.copy(placement = placement)
    }

    fun saveSignedCopy() {
        val state = _uiState.value
        val document = state.document ?: return
        val signaturePath = state.signaturePath ?: return
        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true)
            val result = pdfSigningRepository.createSignedCopy(document, signaturePath, state.placement)
            if (result == null) {
                _uiState.value = _uiState.value.copy(isSaving = false)
                _events.send(SignDocumentEvent.ShowError("Could not create signed PDF."))
                return@launch
            }
            val thumbnail = pdfFileManager.generateThumbnail(result.filePath)
            val newId = documentsRepository.saveSignedCopy(
                sourceDocumentId = document.id,
                fileName = result.fileName,
                fileUri = result.filePath,
                thumbnailUri = thumbnail,
                pageCount = result.pageCount
            )
            _events.send(SignDocumentEvent.NavigateToSignedDocument(newId))
        }
    }

    fun back() {
        _events.trySend(SignDocumentEvent.NavigateBack)
    }
}
