package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * What the user does to the elements on the surface, applied to the session's [state]. Each call
 * runs one reducer step and writes the result only when something changed.
 *
 * Kept out of [SignDocumentViewModel] so the ViewModel owns loading, signature sources and saving,
 * and the editing surface has one entry point the session binds its callbacks to.
 */
internal class SigningElementCommands(
    private val state: MutableStateFlow<SignDocumentUiState>,
    private val textAspectRatio: (String) -> Float
) {
    fun onPageChanged(pageIndex: Int) = update { SigningElementsReducer.changePage(it, pageIndex) }

    fun onPageAspectRatio(ratio: Float) = update { SigningElementsReducer.pageAspectRatio(it, ratio) }

    /** Adds a text, date or check element on top, unless the limits or the text refuse it. */
    fun addText(text: String, kind: TextStampKind) =
        update { SigningElementsReducer.addText(it, text, kind, textAspectRatio) }

    fun editText(id: Long, text: String) = update { SigningElementsReducer.editText(it, id, text, textAspectRatio) }

    fun remove(id: Long) = update { SigningElementsReducer.remove(it, id) }

    fun select(id: Long?) = update { SigningElementsReducer.select(it, id) }

    fun selectAt(xPercent: Float, yPercent: Float) = update { SigningElementsReducer.selectAt(it, xPercent, yPercent) }

    fun place(id: Long, placement: SignaturePlacement) =
        update { SigningElementsReducer.placeElement(it, id, placement) }

    fun move(id: Long, direction: SignatureNudgeDirection) =
        update { SigningElementsReducer.moveElement(it, id, direction) }

    fun resize(id: Long, deltaWidthPercent: Float) =
        update { SigningElementsReducer.resizeElement(it, id, deltaWidthPercent) }

    /** The one write path for element state: a `null` from [step] leaves the state untouched. */
    fun update(step: (SignDocumentUiState) -> SignDocumentUiState?) {
        step(state.value)?.let { state.value = it }
    }
}
