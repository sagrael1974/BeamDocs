package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason

data class SignDocumentUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    // A successful save is terminal for this signing session. The source PDF
    // remains unchanged, but the active editor must not offer an identical save.
    val saveCompleted: Boolean = false,
    // A photo/scan/drawn signature is being processed (cleanSignature etc.). Drives a
    // progress indicator so the screen isn't frozen while the import runs.
    val isImportingSignature: Boolean = false,
    val document: DocumentItem? = null,
    val signaturePreview: Bitmap? = null,
    // File to actually stamp: the transient one-off if one was scanned/picked this
    // session, otherwise the saved default. Never derived implicitly at save time.
    val signaturePath: String? = null,
    // The active signature is a one-off (not the saved default) — offer to keep it
    // after a successful sign, and keep it out of the saved-signature affordances.
    val signatureIsTransient: Boolean = false,
    // A saved default signature exists on disk (drives the "use saved" affordance);
    // independent of whether a transient is currently active.
    val hasSavedSignature: Boolean = false,
    val unavailableReason: SigningUnavailableReason? = null,
    val pageCount: Int = 0,
    val currentPageIndex: Int = 0,
    // Aspect ratio (width/height) of the page currently shown, reported by the pager
    // once its bitmap is rendered. Lets the precise-positioning controls in the sheet
    // clamp the signature vertically without owning the page bitmap. Defaults to A4
    // portrait until a real page arrives.
    val currentPageAspectRatio: Float = 0.7071f,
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
        get() = placementFor(currentPageIndex)

    /** Placement for an arbitrary page — stored one, or the per-page default. */
    fun placementFor(pageIndex: Int): SignaturePlacement =
        placementByPage[pageIndex] ?: SignaturePlacement(
            pageIndex = pageIndex,
            xPercent = 0.32f,
            yPercent = 0.72f,
            widthPercent = 0.36f
        )
}

sealed class SignDocumentEvent {
    data object NavigateBack : SignDocumentEvent()
    data object NavigateToCapacityPaywall : SignDocumentEvent()
    data class SignedCopyReady(
        val document: DocumentItem,
        val canPromoteSignature: Boolean
    ) : SignDocumentEvent()
    data class ShowError(val message: String) : SignDocumentEvent()
    data class ShowSuccess(val message: String) : SignDocumentEvent()
}
