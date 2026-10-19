package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind

data class SignDocumentUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    // A successful save is terminal for this editing session: the host leaves editing, and
    // the editor must not offer the same save again meanwhile.
    val saveCompleted: Boolean = false,
    // A photo/scan/drawn signature is being processed (cleanSignature etc.). Drives a
    // progress indicator so the screen isn't frozen while the import runs.
    val isImportingSignature: Boolean = false,
    val document: DocumentItem? = null,
    // The ink of the signature element, while one is on the surface; set and cleared with it.
    val signaturePreview: Bitmap? = null,
    // File the signature element stamps: the transient one-off if one was scanned/picked this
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
    // clamp the elements vertically without owning the page bitmap. Defaults to A4
    // portrait until a real page arrives.
    val currentPageAspectRatio: Float = 0.7071f,
    val foundSignatureField: Boolean = false,
    // Everything on the surface in stacking order, bottom to top, the signature included when
    // there is one. Save draws them in this order; a tap selects the topmost hit. Memory only:
    // never in SavedStateHandle, so process death drops unsaved edits.
    val elements: List<SigningElement> = emptyList(),
    val selectedElementId: Long? = null,
    // The tool the next tap on the page adds with; a successful insertion clears it.
    val armedTool: SigningAddKind? = null,
    // The text field open above the keyboard, if any. Memory only, like the elements.
    val textDraft: SigningTextDraft? = null,
    // Back or close asked whether to save, discard or keep editing, and has no answer yet.
    // Memory only: a rotation asks again, process death drops it with the changes.
    val confirmingExit: Boolean = false,
    val nextElementId: Long = SigningElement.FIRST_ID,
    // The committed revision the session was opened on, as the session first showed it: what a
    // save publishes against, and what an unchanged session still equals. Null until loaded and
    // for a document that cannot be edited.
    val opened: EditableRevision? = null,
    val errorMessage: String? = null
) {
    /** The elements are no longer the ones the session opened on. */
    val hasChanges: Boolean
        get() = opened != null && revisionElements() != opened.elements

    /**
     * Save applies: something changed, and no save, import, completed save or open text field is
     * in the way. A field is applied with Done first, so Save never publishes text not confirmed.
     */
    val canSave: Boolean
        get() = hasChanges && pageCount > 0 && !isSaving && !saveCompleted && !isImportingSignature &&
            textDraft == null

    /** The signature element, if the session has one. */
    val signatureElement: SigningElement?
        get() = elements.firstOrNull { it.isSignature }

    val hasSignature: Boolean
        get() = signatureElement != null

    /** What [pageIndex] shows, bottom to top. */
    fun elementsOn(pageIndex: Int): List<SigningElement> =
        elements.filter { it.placement.pageIndex == pageIndex }

    /** Text, dates and check marks may be added while [StampLimits] has room on this page. */
    val canAddElement: Boolean
        get() = StampLimits.canAdd(elements.map { it.toPlacedStamp() }, currentPageIndex)

    /**
     * A one-off signature is active and can be promoted to the saved default. Gates
     * the placement-phase "keep this signature" checkbox. Mirrors the ViewModel's
     * `activeTransient` (set together with [signatureIsTransient]).
     */
    val canPromoteSignature: Boolean
        get() = signatureIsTransient
}

sealed class SignDocumentEvent {
    data object NavigateBack : SignDocumentEvent()
    // Terminal success: the elements are now the current revision of the same document. The
    // host leaves editing and shows the document again.
    data class RevisionSaved(val documentId: Long) : SignDocumentEvent()
    data class ShowError(val message: String) : SignDocumentEvent()
}
