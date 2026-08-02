package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason

data class SignDocumentUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val document: DocumentItem? = null,
    val signaturePreview: Bitmap? = null,
    val hasSavedSignature: Boolean = false,
    val unavailableReason: SigningUnavailableReason? = null,
    val pageCount: Int = 0,
    val currentPageIndex: Int = 0,
    val placementByPage: Map<Int, SignaturePlacement> = emptyMap(),
    val foundSignatureField: Boolean = false,
    val userMovedSignature: Boolean = false,
    // A detected field the user hasn't jumped to yet, because they already moved
    // the signature — surfaced as an opt-in "go to found field" action, not applied.
    val pendingFieldSuggestion: SignatureFieldSuggestion? = null,
    val errorMessage: String? = null
) {
    /** Placement for the page currently shown in the pager (the page that will be signed). */
    val currentPlacement: SignaturePlacement
        get() = placementByPage[currentPageIndex] ?: SignaturePlacement(
            pageIndex = currentPageIndex,
            xPercent = 0.32f,
            yPercent = 0.72f,
            widthPercent = 0.36f
        )
}

sealed class SignDocumentEvent {
    data object NavigateBack : SignDocumentEvent()
    data object NavigateToCapacityPaywall : SignDocumentEvent()
    data class SignedCopyReady(val document: DocumentItem) : SignDocumentEvent()
    data class ShowError(val message: String) : SignDocumentEvent()
    data class ShowSuccess(val message: String) : SignDocumentEvent()
}
