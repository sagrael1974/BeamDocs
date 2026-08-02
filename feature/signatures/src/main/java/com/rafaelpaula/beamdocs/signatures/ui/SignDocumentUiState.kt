package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason

data class SignDocumentUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val document: DocumentItem? = null,
    val pagePreview: Bitmap? = null,
    val signaturePreview: Bitmap? = null,
    val hasSavedSignature: Boolean = false,
    val unavailableReason: SigningUnavailableReason? = null,
    val placement: SignaturePlacement = SignaturePlacement(
        xPercent = 0.32f,
        yPercent = 0.72f,
        widthPercent = 0.36f
    ),
    val foundSignatureField: Boolean = false,
    val errorMessage: String? = null
)

sealed class SignDocumentEvent {
    data object NavigateBack : SignDocumentEvent()
    data object NavigateToCapacityPaywall : SignDocumentEvent()
    data class SignedCopyReady(val document: DocumentItem) : SignDocumentEvent()
    data class ShowError(val message: String) : SignDocumentEvent()
    data class ShowSuccess(val message: String) : SignDocumentEvent()
}
