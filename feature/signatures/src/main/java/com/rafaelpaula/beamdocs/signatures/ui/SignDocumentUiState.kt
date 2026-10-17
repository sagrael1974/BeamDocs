package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy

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
    // The placement-phase "keep this signature" opt-in. Checked → the active one-off
    // is promoted to the saved default as part of the save. Only meaningful while a
    // promotable transient is active ([canPromoteSignature]).
    val promoteSignatureOnSave: Boolean = false,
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
    // Text, date and check elements added this session, bottom to top. Session-only by
    // design: never in SavedStateHandle, so process death drops them with the one-off
    // signature (Fill and Sign Lite contract).
    val addedElements: List<SigningElement> = emptyList(),
    val selectedElementId: Long? = null,
    val nextElementId: Long = SigningElement.SIGNATURE_ID + 1,
    val errorMessage: String? = null
) {
    /**
     * Everything on the surface in stacking order, bottom to top: the signature (on the page
     * shown) first, then the added elements in the order they were added. Save draws them in
     * this order; a tap selects the topmost hit.
     */
    val elements: List<SigningElement>
        get() = listOfNotNull(signatureElement(currentPlacement)) + addedElements

    /** What [pageIndex] shows, bottom to top: the signature where it sits on that page, then its elements. */
    fun elementsOn(pageIndex: Int): List<SigningElement> =
        listOfNotNull(signatureElement(placementFor(pageIndex))) +
            addedElements.filter { it.placement.pageIndex == pageIndex }

    /** The element whose frame and handle show; with nothing chosen, the signature as before elements existed. */
    val selectedId: Long
        get() = selectedElementId ?: SigningElement.SIGNATURE_ID

    /** Add is allowed once a signature is placed and while [StampLimits] has room on this page. */
    val canAddElement: Boolean
        get() = signatureElement(currentPlacement) != null &&
            StampLimits.canAdd(addedElements.map { it.toPlacedStamp() }, currentPageIndex)

    private fun signatureElement(placement: SignaturePlacement): SigningElement? {
        val preview = signaturePreview ?: return null
        val ref = signaturePath ?: return null
        return SigningElement(
            id = SigningElement.SIGNATURE_ID,
            content = StampContent.Signature(ref),
            placement = placement,
            aspectRatio = preview.width.toFloat() / preview.height
        )
    }

    /**
     * A one-off signature is active and can be promoted to the saved default. Gates
     * the placement-phase "keep this signature" checkbox. Mirrors the ViewModel's
     * `activeTransient` (set together with [signatureIsTransient]).
     */
    val canPromoteSignature: Boolean
        get() = signatureIsTransient

    /** Placement for the page currently shown in the pager (the page that will be signed). */
    val currentPlacement: SignaturePlacement
        get() = placementFor(currentPageIndex)

    /** Placement for an arbitrary page — stored one, or the per-page default. */
    fun placementFor(pageIndex: Int): SignaturePlacement =
        placementByPage[pageIndex] ?: defaultPlacementFor(pageIndex)

    /**
     * Default placement for a page nobody has touched. Sized by the height it should
     * occupy once the signature bitmap is known, so a tall/narrow signature no longer
     * inherits a width that covers half the page.
     */
    private fun defaultPlacementFor(pageIndex: Int): SignaturePlacement {
        val base = SignatureScalePolicy.defaultPlacement(pageIndex)
        val signature = signaturePreview ?: return base
        val signatureAspectRatio = signature.width.toFloat() / signature.height
        return SignatureScalePolicy.clampPlacement(
            placement = base.copy(
                widthPercent = SignatureScalePolicy.defaultWidthPercent(
                    signatureAspectRatio = signatureAspectRatio,
                    pageAspectRatio = currentPageAspectRatio
                )
            ),
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = currentPageAspectRatio
        )
    }
}

sealed class SignDocumentEvent {
    data object NavigateBack : SignDocumentEvent()
    data object NavigateToCapacityPaywall : SignDocumentEvent()
    // Terminal success: a signed copy now exists. Promotion of a one-off signature is
    // handled during placement (the checkbox), so the terminal event carries only the
    // new document — the host decides where to go and how to confirm.
    data class SignedCopyReady(
        val document: DocumentItem
    ) : SignDocumentEvent()
    data class ShowError(val message: String) : SignDocumentEvent()
    data class ShowSuccess(val message: String) : SignDocumentEvent()
}
