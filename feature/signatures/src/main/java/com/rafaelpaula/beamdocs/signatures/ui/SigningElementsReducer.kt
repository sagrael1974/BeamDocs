package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy

/**
 * Where the signature sits on the page, as pure state transitions.
 *
 * Every gesture, control and detected field ends up here, so the safe margin and the height cap are
 * applied once instead of in each caller's pixel maths. It holds no coroutines and no saved state —
 * the ViewModel persists whatever comes back — which is what makes the geometry testable on its own.
 *
 * A `null` result means "nothing changed"; the caller must then leave the state and the saved
 * handle alone rather than writing an identical value back.
 */
internal object SigningElementsReducer {

    /** The single funnel for user-driven placement: drag, pinch, corner handle, nudge, resize. */
    fun place(state: SignDocumentUiState, placement: SignaturePlacement): SignDocumentUiState {
        val normalized = state.clampToPage(
            placement.copy(pageIndex = state.currentPageIndex, isUserPositioned = true)
        )
        return state.copy(
            placementByPage = state.placementByPage + (state.currentPageIndex to normalized),
            userMovedSignature = true
        )
    }

    /**
     * Re-sizes the current page's stored placement to the height-aware default. The default cannot
     * be computed at load time — the page aspect ratio arrives with the first rendered page and the
     * signature bitmap only when one is chosen — so this runs whenever either lands. Placements
     * marked [SignaturePlacement.isUserPositioned] are left alone.
     */
    fun applyDefaultSizing(state: SignDocumentUiState): SignDocumentUiState? {
        val signature = state.signaturePreview ?: return null
        val stored = state.placementByPage[state.currentPageIndex] ?: return null
        if (stored.isUserPositioned) return null

        val resized = state.clampToPage(
            stored.copy(
                widthPercent = SignatureScalePolicy.defaultWidthPercent(
                    signatureAspectRatio = signature.aspectRatio(),
                    pageAspectRatio = state.currentPageAspectRatio
                )
            )
        )
        if (resized == stored) return null
        return state.copy(
            placementByPage = state.placementByPage + (state.currentPageIndex to resized)
        )
    }

    /**
     * Shows [pageIndex]. The new page may carry a placement seeded before a signature existed,
     * and the aspect-ratio report stays silent when the ratio happens to be unchanged, so the
     * default sizing runs here too.
     */
    fun changePage(state: SignDocumentUiState, pageIndex: Int): SignDocumentUiState? {
        if (pageIndex == state.currentPageIndex || pageIndex !in 0 until state.pageCount) return null
        val paged = state.copy(currentPageIndex = pageIndex)
        return applyDefaultSizing(paged) ?: paged
    }

    /** Records the rendered page's aspect ratio so sheet controls can clamp vertically. */
    fun pageAspectRatio(state: SignDocumentUiState, ratio: Float): SignDocumentUiState? {
        if (!ratio.isFinite() || ratio <= 0f || state.currentPageAspectRatio == ratio) return null
        val measured = state.copy(currentPageAspectRatio = ratio)
        return applyDefaultSizing(measured) ?: measured
    }

    /** [nudge] committed through [place]. */
    fun move(state: SignDocumentUiState, direction: SignatureNudgeDirection): SignDocumentUiState? =
        nudge(state, direction)?.let { place(state, it) }

    /** [resize] committed through [place]. */
    fun resizeBy(state: SignDocumentUiState, deltaWidthPercent: Float): SignDocumentUiState? =
        resize(state, deltaWidthPercent)?.let { place(state, it) }

    /** Precise 1%-of-page move (accessibility action or visible control). */
    fun nudge(state: SignDocumentUiState, direction: SignatureNudgeDirection): SignaturePlacement? {
        val signature = state.signaturePreview ?: return null
        return SignatureScalePolicy.nudgePlacement(
            placement = state.currentPlacement,
            direction = direction,
            signatureAspectRatio = signature.aspectRatio(),
            pageAspectRatio = state.currentPageAspectRatio,
            stepPercent = SignatureScalePolicy.MOVE_STEP_PERCENT
        )
    }

    /** Precise resize by a page-width fraction (positive grows, negative shrinks). */
    fun resize(state: SignDocumentUiState, deltaWidthPercent: Float): SignaturePlacement? {
        val signature = state.signaturePreview ?: return null
        return SignatureScalePolicy.resizePlacement(
            placement = state.currentPlacement,
            deltaWidthPercent = deltaWidthPercent,
            signatureAspectRatio = signature.aspectRatio(),
            pageAspectRatio = state.currentPageAspectRatio
        )
    }

    /**
     * Moves the signature onto a detected field. Width is bounded — a tall signature must not blow
     * past the height cap even in a detected field — but the position is taken verbatim: the field
     * is where the document says to sign, and the safe margin must not nudge the signature off a
     * line that legitimately sits close to the page edge.
     */
    fun applyFieldSuggestion(
        state: SignDocumentUiState,
        suggestion: SignatureFieldSuggestion
    ): SignDocumentUiState {
        val signature = state.signaturePreview
        val placement = SignaturePlacement(
            pageIndex = suggestion.pageIndex,
            xPercent = suggestion.xPercent,
            yPercent = suggestion.yPercent,
            widthPercent = if (signature != null) {
                SignatureScalePolicy.clampWidthForPage(
                    widthPercent = suggestion.widthPercent,
                    signatureAspectRatio = signature.aspectRatio(),
                    pageAspectRatio = state.currentPageAspectRatio
                )
            } else {
                SignatureScalePolicy.clampWidth(suggestion.widthPercent)
            },
            // Detected geometry is a deliberate placement — the height-aware default
            // must not size it back to a generic width.
            isUserPositioned = true
        )
        return state.copy(
            currentPageIndex = suggestion.pageIndex,
            placementByPage = state.placementByPage + (suggestion.pageIndex to placement),
            foundSignatureField = true
        )
    }

    /** Clamp against the page currently shown, using the active signature's aspect ratio. */
    private fun SignDocumentUiState.clampToPage(placement: SignaturePlacement): SignaturePlacement {
        val signature = signaturePreview
            ?: return placement.copy(
                widthPercent = SignatureScalePolicy.clampWidth(placement.widthPercent)
            )
        return SignatureScalePolicy.clampPlacement(
            placement = placement,
            signatureAspectRatio = signature.aspectRatio(),
            pageAspectRatio = currentPageAspectRatio
        )
    }

    private fun Bitmap.aspectRatio(): Float = width.toFloat() / height
}
