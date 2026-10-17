package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signatures.policy.StampSizeBounds

/**
 * Where the signature and the added text, date and check elements sit on the page, as pure state
 * transitions. Each element clamps by its own aspect ratio; text also by the readability floor.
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

    /**
     * Adds a text, date or check element on top of the stack, on the page shown, just above the
     * signature, and selects it. Refused (`null`) without a placed signature, at the [StampLimits],
     * for text [TextStampSpec] would not produce after normalizing, or without a usable aspect.
     */
    fun addText(
        state: SignDocumentUiState,
        rawText: String,
        kind: TextStampKind,
        aspectRatio: (String) -> Float
    ): SignDocumentUiState? {
        if (!state.canAddElement) return null
        val text = TextStampSpec.normalize(rawText)
        if (!TextStampSpec.isPlaceable(text)) return null
        val aspect = aspectRatio(text).takeIf { it.isFinite() && it > 0f } ?: return null
        val page = state.currentPageIndex
        val width = SignatureScalePolicy.defaultWidthPercent(aspect, state.currentPageAspectRatio, StampSizeBounds.Text)
        val step = SignatureScalePolicy.heightPercent(width, aspect, state.currentPageAspectRatio) + NEW_ELEMENT_GAP_PERCENT
        val alreadyOnPage = state.addedElements.count { it.placement.pageIndex == page }
        val anchor = state.currentPlacement
        val element = SigningElement(
            id = state.nextElementId,
            content = StampContent.Text(text, kind),
            placement = SignatureScalePolicy.clampPlacement(
                placement = SignaturePlacement(
                    pageIndex = page,
                    xPercent = anchor.xPercent,
                    yPercent = anchor.yPercent - step * (alreadyOnPage + 1),
                    widthPercent = width,
                    isUserPositioned = true
                ),
                signatureAspectRatio = aspect,
                pageAspectRatio = state.currentPageAspectRatio,
                bounds = StampSizeBounds.Text
            ),
            aspectRatio = aspect
        )
        return state.copy(
            addedElements = state.addedElements + element,
            selectedElementId = element.id,
            nextElementId = element.id + 1
        )
    }

    /**
     * Replaces an element's text in place: same id, same stacking position, same kind (a date
     * edited by hand stays a date), same position and rendered height under the new aspect.
     */
    fun editText(
        state: SignDocumentUiState,
        id: Long,
        rawText: String,
        aspectRatio: (String) -> Float
    ): SignDocumentUiState? {
        val element = state.addedElements.firstOrNull { it.id == id } ?: return null
        val content = element.content as? StampContent.Text ?: return null
        val text = TextStampSpec.normalize(rawText)
        if (!TextStampSpec.isPlaceable(text) || text == content.text) return null
        val aspect = aspectRatio(text).takeIf { it.isFinite() && it > 0f } ?: return null
        val edited = element.copy(
            content = content.copy(text = text),
            placement = element.placement.copy(widthPercent = element.placement.widthPercent * aspect / element.aspectRatio),
            aspectRatio = aspect
        )
        return state.replace(edited.copy(placement = state.clampElement(edited.placement, edited)))
    }

    /** Removes an added element; the signature cannot be removed here. */
    fun remove(state: SignDocumentUiState, id: Long): SignDocumentUiState? {
        if (state.addedElements.none { it.id == id }) return null
        return state.copy(
            addedElements = state.addedElements.filterNot { it.id == id },
            selectedElementId = state.selectedElementId.takeUnless { it == id }
        )
    }

    /** Selects [id] (`null` clears). Selection never changes the stacking order. */
    fun select(state: SignDocumentUiState, id: Long?): SignDocumentUiState? {
        if (id == state.selectedElementId) return null
        if (id != null && state.elements.none { it.id == id }) return null
        return state.copy(selectedElementId = id)
    }

    /** A tap at a normalized point on the page shown selects the topmost element under it. */
    fun selectAt(state: SignDocumentUiState, xPercent: Float, yPercent: Float): SignDocumentUiState? {
        val hit = state.elements.lastOrNull { element ->
            val box = element.placement
            val height = SignatureScalePolicy.heightPercent(box.widthPercent, element.aspectRatio, state.currentPageAspectRatio)
            box.pageIndex == state.currentPageIndex &&
                xPercent in box.xPercent..(box.xPercent + box.widthPercent) &&
                yPercent in box.yPercent..(box.yPercent + height)
        }
        return select(state, hit?.id)
    }

    /** Drag/pinch result for any element; the signature goes through [place] as before. */
    fun placeElement(state: SignDocumentUiState, id: Long, placement: SignaturePlacement): SignDocumentUiState? {
        if (id == SigningElement.SIGNATURE_ID) return place(state, placement)
        val element = state.addedElements.firstOrNull { it.id == id } ?: return null
        val moved = placement.copy(pageIndex = element.placement.pageIndex, isUserPositioned = true)
        return state.replace(element.copy(placement = state.clampElement(moved, element)))
    }

    /** Precise move for any element; the signature goes through [move] as before. */
    fun moveElement(state: SignDocumentUiState, id: Long, direction: SignatureNudgeDirection): SignDocumentUiState? {
        if (id == SigningElement.SIGNATURE_ID) return move(state, direction)
        val element = state.addedElements.firstOrNull { it.id == id } ?: return null
        val moved = SignatureScalePolicy.nudgePlacement(
            placement = element.placement,
            direction = direction,
            signatureAspectRatio = element.aspectRatio,
            pageAspectRatio = state.currentPageAspectRatio,
            stepPercent = SignatureScalePolicy.MOVE_STEP_PERCENT,
            bounds = StampSizeBounds.Text
        )
        return state.replace(element.copy(placement = moved))
    }

    /** Precise resize for any element, clamped by its own aspect and the readability floor. */
    fun resizeElement(state: SignDocumentUiState, id: Long, deltaWidthPercent: Float): SignDocumentUiState? {
        if (id == SigningElement.SIGNATURE_ID) return resizeBy(state, deltaWidthPercent)
        val element = state.addedElements.firstOrNull { it.id == id } ?: return null
        val resized = SignatureScalePolicy.resizePlacement(
            placement = element.placement,
            deltaWidthPercent = deltaWidthPercent,
            signatureAspectRatio = element.aspectRatio,
            pageAspectRatio = state.currentPageAspectRatio,
            bounds = StampSizeBounds.Text
        )
        return state.replace(element.copy(placement = resized))
    }

    private fun SignDocumentUiState.clampElement(placement: SignaturePlacement, element: SigningElement) =
        SignatureScalePolicy.clampPlacement(
            placement = placement,
            signatureAspectRatio = element.aspectRatio,
            pageAspectRatio = currentPageAspectRatio,
            bounds = StampSizeBounds.Text
        )

    private fun SignDocumentUiState.replace(element: SigningElement): SignDocumentUiState? {
        val updated = addedElements.map { if (it.id == element.id) element else it }
        return if (updated == addedElements) null else copy(addedElements = updated)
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

    // Vertical air between a new element and the one below it.
    private const val NEW_ELEMENT_GAP_PERCENT = 0.01f
}
