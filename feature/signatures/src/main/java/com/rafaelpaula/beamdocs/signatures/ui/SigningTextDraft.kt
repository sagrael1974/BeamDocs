package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.ui.geometry.Rect
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy

/**
 * Why a text field opens. [Edit] carries only the id: the text is document content and is
 * read from the signing state when the field opens, never kept in the request. An addition
 * carries the point the user tapped, or none to stack it as before.
 */
internal sealed interface StampTextRequest {
    data class AddText(val at: PagePoint? = null) : StampTextRequest
    data class AddDate(val at: PagePoint? = null) : StampTextRequest
    data class Edit(val id: Long) : StampTextRequest
}

/**
 * The one text field being typed above the keyboard: a new element waiting at its point, or
 * new text for an existing one. It lives in [SignDocumentUiState] - memory only, so a rotation
 * keeps it and process death drops it, like every unsaved edit.
 */
data class SigningTextDraft(val target: Target, val kind: TextStampKind, val text: String) {
    sealed interface Target {
        data class New(val at: PagePoint?) : Target
        data class Existing(val id: Long) : Target
    }

    val canApply: Boolean get() = canApply(text)

    companion object {
        /** Done applies text that is still something once [TextStampSpec] has normalized it. */
        fun canApply(text: String): Boolean = TextStampSpec.normalize(text).isNotEmpty()
    }
}

/** What the keyboard panel and the page do with the draft. */
internal class SigningTextDraftActions(
    val onOpen: (StampTextRequest) -> Unit,
    val onTextChange: (String) -> Unit,
    val onMove: (PagePoint) -> Unit,
    val onApply: () -> Unit,
    val onCancel: () -> Unit
)

/**
 * The draft's transitions. Applying goes through [SigningElementsReducer], so a typed text is
 * placed, normalized and clamped exactly like any other; nothing here writes a PDF. A `null`
 * result means "nothing changed".
 */
internal object SigningTextDraftReducer {

    /** Opens the field for [request]: empty for text, [today] for a date, the element's text to edit. */
    fun open(state: SignDocumentUiState, request: StampTextRequest, today: () -> String): SignDocumentUiState? {
        if (state.textDraft != null) return null
        val draft = when (request) {
            is StampTextRequest.AddText -> if (!state.canAddElement) return null else
                SigningTextDraft(SigningTextDraft.Target.New(request.at), TextStampKind.Text, "")
            is StampTextRequest.AddDate -> if (!state.canAddElement) return null else
                SigningTextDraft(SigningTextDraft.Target.New(request.at), TextStampKind.Date, today())
            is StampTextRequest.Edit -> {
                val content = state.elements.firstOrNull { it.id == request.id }?.content as? StampContent.Text
                    ?: return null
                if (content.kind == TextStampKind.Check) return null
                SigningTextDraft(SigningTextDraft.Target.Existing(request.id), content.kind, content.text)
            }
        }
        return state.copy(textDraft = draft)
    }

    /** The field's text, capped at the stamp limit as it is typed. */
    fun type(state: SignDocumentUiState, raw: String): SignDocumentUiState? {
        val draft = state.textDraft ?: return null
        val text = TextStampSpec.capLength(raw)
        if (text == draft.text) return null
        return state.copy(textDraft = draft.copy(text = text))
    }

    /** A tap on the page while a new element is typed moves where it will go. */
    fun moveTo(state: SignDocumentUiState, point: PagePoint): SignDocumentUiState? {
        val draft = state.textDraft ?: return null
        if (draft.target !is SigningTextDraft.Target.New || draft.target.at == point) return null
        return state.copy(textDraft = draft.copy(target = SigningTextDraft.Target.New(point)))
    }

    /**
     * Done: the draft becomes an element of the session (selected), or the existing element's
     * text. Text that normalizes to nothing is not applied, so clearing a field never deletes
     * its element; unchanged text just closes the field.
     */
    fun apply(state: SignDocumentUiState, aspectRatio: (String) -> Float): SignDocumentUiState? {
        val draft = state.textDraft ?: return null
        if (!draft.canApply) return null
        val closed = state.copy(textDraft = null)
        return when (val target = draft.target) {
            is SigningTextDraft.Target.New ->
                SigningElementsReducer.addText(closed, draft.text, draft.kind, aspectRatio, target.at)
            is SigningTextDraft.Target.Existing ->
                SigningElementsReducer.editText(closed, target.id, draft.text, aspectRatio) ?: closed
        }
    }

    /** Cancel: only this field goes; an existing element keeps its text, a new one never existed. */
    fun cancel(state: SignDocumentUiState): SignDocumentUiState? =
        if (state.textDraft == null) null else state.copy(textDraft = null)

    /** What the page shows while typing: the session with the draft applied, if it applies. */
    fun shown(state: SignDocumentUiState, aspectRatio: (String) -> Float): SignDocumentUiState =
        if (state.textDraft == null) state else apply(state, aspectRatio) ?: state

    /**
     * Where the typed text is on its page, as fractions of the page: its element as [shown]
     * draws it, else the point a new one waits at. Null with nothing typed, or a new text with
     * nothing in it yet and no point (it will be stacked). Geometry only, never the text.
     */
    fun editingBounds(state: SignDocumentUiState, shown: SignDocumentUiState): Rect? {
        val draft = state.textDraft ?: return null
        val id = when (val target = draft.target) {
            is SigningTextDraft.Target.Existing -> target.id
            // A new text has an element only once the draft applies; [shown] selects it.
            is SigningTextDraft.Target.New -> shown.selectedElementId.takeIf { shown !== state }
        }
        val element = shown.elements.firstOrNull { it.id == id }
        if (element == null) {
            val at = (draft.target as? SigningTextDraft.Target.New)?.at ?: return null
            return Rect(at.xPercent, at.yPercent, at.xPercent, at.yPercent)
        }
        val placement = element.placement
        val height = SignatureScalePolicy.heightPercent(placement.widthPercent, element.aspectRatio, shown.currentPageAspectRatio)
        return Rect(
            left = placement.xPercent,
            top = placement.yPercent,
            right = placement.xPercent + placement.widthPercent,
            bottom = placement.yPercent + height
        )
    }
}
