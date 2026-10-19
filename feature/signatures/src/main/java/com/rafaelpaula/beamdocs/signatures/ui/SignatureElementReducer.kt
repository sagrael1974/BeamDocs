package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signatures.ui.SigningElementsReducer.clamp
import com.rafaelpaula.beamdocs.signatures.ui.SigningElementsReducer.replace

/**
 * What only the signature element does, as pure state transitions: taking its ink, its
 * height-aware default size and moving onto a detected signature field.
 *
 * The signature sits on one page. It does not follow paging: a session that shows another page
 * leaves it where it was placed, and the save stamps it there.
 */
internal object SignatureElementReducer {

    /**
     * Puts [ink] on the surface as the signature. Without a signature yet, it is added on top, on
     * the page shown, at the default place and size, and selected. An existing signature takes the
     * new ink where it is: re-sized to the default unless it was positioned by hand, otherwise only
     * clamped for the new aspect.
     */
    fun putSignature(
        state: SignDocumentUiState,
        ink: Bitmap,
        ref: String,
        isTransient: Boolean
    ): SignDocumentUiState {
        val aspect = ink.aspectRatio()
        val inked = state.copy(signaturePreview = ink, signaturePath = ref, signatureIsTransient = isTransient)
        val existing = state.signatureElement
        if (existing == null) {
            val base = SignatureScalePolicy.defaultPlacement(state.currentPageIndex)
            val element = SigningElement(
                id = state.nextElementId,
                content = StampContent.Signature(ref),
                placement = SignatureScalePolicy.clampPlacement(
                    placement = base.copy(
                        widthPercent = SignatureScalePolicy.defaultWidthPercent(aspect, state.currentPageAspectRatio)
                    ),
                    signatureAspectRatio = aspect,
                    pageAspectRatio = state.currentPageAspectRatio
                ),
                aspectRatio = aspect
            )
            return inked.copy(
                elements = state.elements + element,
                selectedElementId = element.id,
                nextElementId = element.id + 1
            )
        }
        val relinked = existing.copy(content = StampContent.Signature(ref), aspectRatio = aspect)
        val placed = relinked.copy(placement = inked.clamp(relinked.placement, relinked))
        val updated = inked.replace(placed) ?: inked
        return applyDefaultSizing(updated) ?: updated
    }

    /**
     * Re-sizes a signature on the page shown that nobody positioned to the height-aware default.
     * The default depends on the page's aspect, which arrives with the first rendered page, and on
     * the ink, which arrives when one is chosen, so this runs whenever either lands.
     */
    fun applyDefaultSizing(state: SignDocumentUiState): SignDocumentUiState? {
        val signature = state.signatureElement ?: return null
        val stored = signature.placement
        if (stored.isUserPositioned || stored.pageIndex != state.currentPageIndex) return null
        val resized = state.clamp(
            stored.copy(
                widthPercent = SignatureScalePolicy.defaultWidthPercent(
                    signatureAspectRatio = signature.aspectRatio,
                    pageAspectRatio = state.currentPageAspectRatio
                )
            ),
            signature
        )
        if (resized == stored) return null
        return state.replace(signature.copy(placement = resized))
    }

    /**
     * Moves a signature that nobody positioned onto a detected field, when the field is on the
     * page the signature sits on. Width is bounded — a tall signature must not blow past the
     * height cap even in a detected field — but the position is taken verbatim: the field is where
     * the document says to sign, and the safe margin must not nudge the signature off a line that
     * legitimately sits close to the page edge. Never changes the page shown.
     */
    fun applyFieldSuggestion(
        state: SignDocumentUiState,
        suggestion: SignatureFieldSuggestion
    ): SignDocumentUiState? {
        val signature = state.signatureElement ?: return null
        if (signature.placement.isUserPositioned || signature.placement.pageIndex != suggestion.pageIndex) return null
        val placement = signature.placement.copy(
            xPercent = suggestion.xPercent,
            yPercent = suggestion.yPercent,
            widthPercent = SignatureScalePolicy.clampWidthForPage(
                widthPercent = suggestion.widthPercent,
                signatureAspectRatio = signature.aspectRatio,
                pageAspectRatio = state.currentPageAspectRatio
            ),
            // Detected geometry is a deliberate placement — the height-aware default
            // must not size it back to a generic width.
            isUserPositioned = true
        )
        val moved = state.replace(signature.copy(placement = placement)) ?: state
        return moved.copy(foundSignatureField = true)
    }

    private fun Bitmap.aspectRatio(): Float = width.toFloat() / height
}
