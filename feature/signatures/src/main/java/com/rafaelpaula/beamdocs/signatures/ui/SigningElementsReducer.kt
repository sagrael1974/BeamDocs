package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.policy.ResizeFactor
import com.rafaelpaula.beamdocs.signatures.policy.ResizeReach
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signatures.policy.StampSizeBounds
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind

/** A point on the page shown, as fractions of its width and height from the top-left corner. */
data class PagePoint(val xPercent: Float, val yPercent: Float)

/**
 * Where the elements sit on the page, as pure state transitions. Each element clamps by its own
 * aspect ratio and size bounds (the signature its own, text the readability floor). The signature
 * is one element among the others; what only the signature does — choosing its ink, the default
 * size, a detected field — is [SignatureElementReducer].
 *
 * Every gesture and control ends up here, so the safe margin and the height cap are applied once
 * instead of in each caller's pixel maths. It holds no coroutines and no saved state, which is what
 * makes the geometry testable on its own.
 *
 * A `null` result means "nothing changed"; the caller must then leave the state alone rather than
 * writing an identical value back.
 */
internal object SigningElementsReducer {

    /**
     * Shows [pageIndex]. Elements stay on their own pages; a signature on the new page that was
     * never positioned by hand takes the default size there.
     */
    fun changePage(state: SignDocumentUiState, pageIndex: Int): SignDocumentUiState? {
        if (pageIndex == state.currentPageIndex || pageIndex !in 0 until state.pageCount) return null
        val paged = state.copy(currentPageIndex = pageIndex)
        return SignatureElementReducer.applyDefaultSizing(paged) ?: paged
    }

    /** Records the rendered page's aspect ratio so sheet controls can clamp vertically. */
    fun pageAspectRatio(state: SignDocumentUiState, ratio: Float): SignDocumentUiState? {
        if (!ratio.isFinite() || ratio <= 0f || state.currentPageAspectRatio == ratio) return null
        val measured = state.copy(currentPageAspectRatio = ratio)
        return SignatureElementReducer.applyDefaultSizing(measured) ?: measured
    }

    /**
     * Arms [kind] for the next tap on the page, or disarms it when it is armed already. Nothing can
     * be armed once the [com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits] are reached.
     * Arming clears the selection, so the element's toolbar never shows beside a tool's prompt.
     */
    fun arm(state: SignDocumentUiState, kind: SigningAddKind): SignDocumentUiState? {
        if (state.armedTool == kind) return state.copy(armedTool = null)
        if (!state.canAddElement) return null
        return state.copy(armedTool = kind, selectedElementId = null)
    }

    /**
     * Adds a text, date or check element on top of the stack, on the page shown, and selects it.
     * At [at], the point the user tapped, text starts there and a check mark is centred on it, both
     * centred on it vertically; without a point it goes just above the signature when it is on this
     * page. A successful insertion consumes the armed tool. Refused (`null`) at the
     * [com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits], for text [TextStampSpec] would
     * not produce after normalizing, or without a usable aspect. No signature is needed.
     */
    fun addText(
        state: SignDocumentUiState,
        rawText: String,
        kind: TextStampKind,
        aspectRatio: (String) -> Float,
        at: PagePoint? = null
    ): SignDocumentUiState? {
        if (!state.canAddElement) return null
        val text = TextStampSpec.normalize(rawText)
        if (!TextStampSpec.isPlaceable(text)) return null
        val aspect = aspectRatio(text).takeIf { it.isFinite() && it > 0f } ?: return null
        val page = state.currentPageIndex
        val width = SignatureScalePolicy.defaultWidthPercent(aspect, state.currentPageAspectRatio, StampSizeBounds.Text)
        val height = SignatureScalePolicy.heightPercent(width, aspect, state.currentPageAspectRatio)
        val element = SigningElement(
            id = state.nextElementId,
            content = StampContent.Text(text, kind),
            placement = SignatureScalePolicy.clampPlacement(
                placement = if (at != null) {
                    SignaturePlacement(
                        pageIndex = page,
                        xPercent = if (kind == TextStampKind.Check) at.xPercent - width / 2 else at.xPercent,
                        yPercent = at.yPercent - height / 2,
                        widthPercent = width,
                        isUserPositioned = true
                    )
                } else {
                    stackedPlacement(state, page, width, height)
                },
                signatureAspectRatio = aspect,
                pageAspectRatio = state.currentPageAspectRatio,
                bounds = StampSizeBounds.Text
            ),
            aspectRatio = aspect
        )
        return state.copy(
            elements = state.elements + element,
            selectedElementId = element.id,
            nextElementId = element.id + 1,
            armedTool = null
        )
    }

    /** Without a tapped point: just above the signature on this page, one element over the other. */
    private fun stackedPlacement(state: SignDocumentUiState, page: Int, width: Float, height: Float): SignaturePlacement {
        val onPage = state.elementsOn(page)
        val alreadyOnPage = onPage.count { !it.isSignature }
        val anchor = onPage.lastOrNull { it.isSignature }?.placement ?: SignatureScalePolicy.defaultPlacement(page)
        return SignaturePlacement(
            pageIndex = page,
            xPercent = anchor.xPercent,
            yPercent = anchor.yPercent - (height + NEW_ELEMENT_GAP_PERCENT) * (alreadyOnPage + 1),
            widthPercent = width,
            isUserPositioned = true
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
        val element = state.elements.firstOrNull { it.id == id } ?: return null
        val content = element.content as? StampContent.Text ?: return null
        val text = TextStampSpec.normalize(rawText)
        if (!TextStampSpec.isPlaceable(text) || text == content.text) return null
        val aspect = aspectRatio(text).takeIf { it.isFinite() && it > 0f } ?: return null
        val edited = element.copy(
            content = content.copy(text = text),
            placement = element.placement.copy(widthPercent = element.placement.widthPercent * aspect / element.aspectRatio),
            aspectRatio = aspect
        )
        return state.replace(edited.copy(placement = state.clamp(edited.placement, edited)))
    }

    /** Removes any element; removing the signature also lets go of its ink and keep choice. */
    fun remove(state: SignDocumentUiState, id: Long): SignDocumentUiState? {
        val element = state.elements.firstOrNull { it.id == id } ?: return null
        val removed = state.copy(
            elements = state.elements - element,
            selectedElementId = state.selectedElementId.takeUnless { it == id }
        )
        if (!element.isSignature) return removed
        return removed.copy(
            signaturePreview = null,
            signaturePath = null,
            signatureIsTransient = false,
            promoteSignatureOnSave = false,
            foundSignatureField = false
        )
    }

    /**
     * Selects [id] (`null` clears). Selecting an element puts an armed tool away, as arming
     * clears the selection. Selection never changes the stacking order.
     */
    fun select(state: SignDocumentUiState, id: Long?): SignDocumentUiState? {
        if (id == state.selectedElementId) return null
        if (id != null && state.elements.none { it.id == id }) return null
        return state.copy(selectedElementId = id, armedTool = if (id != null) null else state.armedTool)
    }

    /** A tap at a normalized point on the page shown selects the topmost element under it. */
    fun selectAt(state: SignDocumentUiState, xPercent: Float, yPercent: Float): SignDocumentUiState? {
        val hit = state.elementsOn(state.currentPageIndex).lastOrNull { element ->
            val box = element.placement
            val height = SignatureScalePolicy.heightPercent(box.widthPercent, element.aspectRatio, state.currentPageAspectRatio)
            xPercent in box.xPercent..(box.xPercent + box.widthPercent) &&
                yPercent in box.yPercent..(box.yPercent + height)
        }
        return select(state, hit?.id)
    }

    /** The single funnel for drag, pinch and corner handle; the element keeps its page. */
    fun placeElement(state: SignDocumentUiState, id: Long, placement: SignaturePlacement): SignDocumentUiState? {
        val element = state.elements.firstOrNull { it.id == id } ?: return null
        val moved = placement.copy(pageIndex = element.placement.pageIndex, isUserPositioned = true)
        return state.replace(element.copy(placement = state.clamp(moved, element)))
    }

    /** Precise 1%-of-page move (accessibility action or visible control). */
    fun moveElement(state: SignDocumentUiState, id: Long, direction: SignatureNudgeDirection): SignDocumentUiState? {
        val element = state.elements.firstOrNull { it.id == id } ?: return null
        val moved = SignatureScalePolicy.nudgePlacement(
            placement = element.placement,
            direction = direction,
            signatureAspectRatio = element.aspectRatio,
            pageAspectRatio = state.currentPageAspectRatio,
            stepPercent = SignatureScalePolicy.MOVE_STEP_PERCENT,
            bounds = element.sizeBounds
        )
        return state.replace(element.copy(placement = moved.copy(isUserPositioned = true)))
    }

    /** One − or + step by [factor], clamped by the element's own aspect and bounds. */
    fun resizeElement(state: SignDocumentUiState, id: Long, factor: ResizeFactor): SignDocumentUiState? {
        val element = state.elements.firstOrNull { it.id == id } ?: return null
        val resized = SignatureScalePolicy.resizePlacement(
            placement = element.placement,
            factor = factor,
            signatureAspectRatio = element.aspectRatio,
            pageAspectRatio = state.currentPageAspectRatio,
            bounds = element.sizeBounds
        )
        return state.replace(element.copy(placement = resized.copy(isUserPositioned = true)))
    }

    /** Which of − and + still change [element] on a page of [pageAspectRatio]. */
    fun resizeReach(element: SigningElement, pageAspectRatio: Float): ResizeReach =
        SignatureScalePolicy.resizeReach(
            placement = element.placement,
            signatureAspectRatio = element.aspectRatio,
            pageAspectRatio = pageAspectRatio,
            bounds = element.sizeBounds
        )

    /** Clamp against the page currently shown, by the element's own aspect and bounds. */
    internal fun SignDocumentUiState.clamp(placement: SignaturePlacement, element: SigningElement) =
        SignatureScalePolicy.clampPlacement(
            placement = placement,
            signatureAspectRatio = element.aspectRatio,
            pageAspectRatio = currentPageAspectRatio,
            bounds = element.sizeBounds
        )

    internal fun SignDocumentUiState.replace(element: SigningElement): SignDocumentUiState? {
        val updated = elements.map { if (it.id == element.id) element else it }
        return if (updated == elements) null else copy(elements = updated)
    }

    // Vertical air between a new element and the one below it.
    private const val NEW_ELEMENT_GAP_PERCENT = 0.01f
}
