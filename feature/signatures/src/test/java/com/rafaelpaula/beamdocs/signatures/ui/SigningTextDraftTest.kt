package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.ui.geometry.Rect
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The keyboard field on the reducer: it opens empty, with today's date or with the element's
 * text; the page shows what is typed; Done applies it to the session once, Cancel drops only
 * the field, and text that normalizes to nothing is never applied - so clearing a field does
 * not delete its element.
 */
class SigningTextDraftTest {

    private val aspect: (String) -> Float = { text -> 1f + text.length * 0.5f }
    private val point = PagePoint(0.2f, 0.4f)

    @Test
    fun `text opens empty at the tapped point, a date with today`() {
        val text = checkNotNull(open(StampTextRequest.AddText(point))).textDraft
        val date = checkNotNull(open(StampTextRequest.AddDate(point))).textDraft

        assertEquals(SigningTextDraft(SigningTextDraft.Target.New(point), TextStampKind.Text, ""), text)
        assertEquals(SigningTextDraft(SigningTextDraft.Target.New(point), TextStampKind.Date, "19.10.2026"), date)
    }

    @Test
    fun `nothing opens at the limit, over an open field, or for a check mark`() {
        var full = editable()
        repeat(StampLimits.MAX_ADDED_PER_PAGE) {
            full = checkNotNull(SigningElementsReducer.addText(full, "Line $it", TextStampKind.Text, aspect))
        }
        val typing = checkNotNull(open(StampTextRequest.AddText(point)))
        val check = checkNotNull(SigningElementsReducer.addText(editable(), TextStampSpec.CHECK_MARK, TextStampKind.Check, aspect))

        assertNull(SigningTextDraftReducer.open(full, StampTextRequest.AddText(point)) { "" })
        assertNull(SigningTextDraftReducer.open(typing, StampTextRequest.AddDate(point)) { "" })
        assertNull(SigningTextDraftReducer.open(check, StampTextRequest.Edit(check.elements.single().id)) { "" })
    }

    @Test
    fun `done places the typed text at the point, selected, once`() {
        val typed = type(checkNotNull(open(StampTextRequest.AddText(point), armed = SigningAddKind.Text)), "Zażółć gęślą jaźń")

        val applied = checkNotNull(SigningTextDraftReducer.apply(typed, aspect))

        val element = applied.elements.single()
        val height = SignatureScalePolicy.heightPercent(element.placement.widthPercent, element.aspectRatio, applied.currentPageAspectRatio)
        assertEquals(StampContent.Text("Zażółć gęślą jaźń", TextStampKind.Text), element.content)
        assertEquals(0.2f, element.placement.xPercent, 0.0001f)
        assertEquals(0.4f, element.placement.yPercent + height / 2, 0.0001f)
        assertEquals(element.id, applied.selectedElementId)
        assertNull(applied.textDraft)
        assertNull(applied.armedTool)
        // A second Done finds no field: nothing is added twice.
        assertNull(SigningTextDraftReducer.apply(applied, aspect))
    }

    @Test
    fun `whitespace is not applied and keeps the field`() {
        val typed = type(checkNotNull(open(StampTextRequest.AddText(point))), "   ")

        assertNull(SigningTextDraftReducer.apply(typed, aspect))
        assertFalse(typed.textDraft!!.canApply)
    }

    @Test
    fun `editing replaces the text of the same element, and a cleared field deletes nothing`() {
        val placed = checkNotNull(SigningElementsReducer.addText(editable(), "Berlin", TextStampKind.Date, aspect, point))
        val id = placed.elements.single().id
        val editing = checkNotNull(SigningTextDraftReducer.open(placed, StampTextRequest.Edit(id)) { "" })
        assertEquals(SigningTextDraft(SigningTextDraft.Target.Existing(id), TextStampKind.Date, "Berlin"), editing.textDraft)

        val edited = checkNotNull(SigningTextDraftReducer.apply(type(editing, "Hamburg"), aspect))
        assertEquals(StampContent.Text("Hamburg", TextStampKind.Date), edited.elements.single().content)
        assertEquals(id, edited.elements.single().id)
        assertNull(edited.textDraft)

        assertNull(SigningTextDraftReducer.apply(type(editing, ""), aspect))
        assertEquals(placed.elements, type(editing, "").elements)
    }

    @Test
    fun `cancel drops only the field`() {
        val placed = checkNotNull(SigningElementsReducer.addText(editable(), "Berlin", TextStampKind.Text, aspect, point))
        val editing = checkNotNull(SigningTextDraftReducer.open(placed, StampTextRequest.Edit(placed.elements.single().id)) { "" })
        val adding = type(checkNotNull(open(StampTextRequest.AddText(point), armed = SigningAddKind.Text)), "Jan")

        assertEquals(placed, SigningTextDraftReducer.cancel(type(editing, "Hamburg")))
        val cancelled = checkNotNull(SigningTextDraftReducer.cancel(adding))
        assertTrue(cancelled.elements.isEmpty())
        // The tool stays armed, as after a cancelled dialog before.
        assertEquals(SigningAddKind.Text, cancelled.armedTool)
    }

    @Test
    fun `the page shows the typed text in place without applying it`() {
        val typing = type(checkNotNull(open(StampTextRequest.AddText(point))), "Jan")

        val shown = SigningTextDraftReducer.shown(typing, aspect)

        assertEquals(StampContent.Text("Jan", TextStampKind.Text), shown.elements.single().content)
        assertTrue("applied while typing", typing.elements.isEmpty())
        assertTrue(SigningTextDraftReducer.shown(type(typing, " "), aspect).elements.isEmpty())
    }

    @Test
    fun `a tap moves a new field, not an existing one`() {
        val typing = checkNotNull(open(StampTextRequest.AddText(point)))
        val moved = checkNotNull(SigningTextDraftReducer.moveTo(typing, PagePoint(0.7f, 0.8f)))
        assertEquals(SigningTextDraft.Target.New(PagePoint(0.7f, 0.8f)), moved.textDraft?.target)

        val placed = checkNotNull(SigningElementsReducer.addText(editable(), "Berlin", TextStampKind.Text, aspect, point))
        val editing = checkNotNull(SigningTextDraftReducer.open(placed, StampTextRequest.Edit(placed.elements.single().id)) { "" })
        assertNull(SigningTextDraftReducer.moveTo(editing, PagePoint(0.7f, 0.8f)))
    }

    @Test
    fun `typing is capped at the stamp limit`() {
        val typing = checkNotNull(open(StampTextRequest.AddText(point)))

        val typed = type(typing, "x".repeat(TextStampSpec.MAX_CODE_POINTS + 10))

        assertEquals(TextStampSpec.MAX_CODE_POINTS, typed.textDraft!!.text.length)
    }

    @Test
    fun `save waits for done`() {
        // The session already has a change, so only the open field holds Save back.
        val changed = checkNotNull(SigningElementsReducer.addText(editable(), "Berlin", TextStampKind.Text, aspect))
        assertTrue(changed.canSave)
        val typed = type(checkNotNull(SigningTextDraftReducer.open(changed, StampTextRequest.AddText(point)) { "" }), "Jan")
        assertFalse(typed.canSave)

        assertTrue(checkNotNull(SigningTextDraftReducer.apply(typed, aspect)).canSave)
    }

    @Test
    fun `the page keeps the point a new text waits at, then its element as it grows`() {
        val waiting = checkNotNull(open(StampTextRequest.AddText(point)))
        assertEquals(Rect(0.2f, 0.4f, 0.2f, 0.4f), SigningTextDraftReducer.editingBounds(waiting, SigningTextDraftReducer.shown(waiting, aspect)))

        val typing = type(waiting, "Jan")
        val shown = SigningTextDraftReducer.shown(typing, aspect)
        val element = shown.elements.single()
        val height = SignatureScalePolicy.heightPercent(element.placement.widthPercent, element.aspectRatio, shown.currentPageAspectRatio)
        val bounds = checkNotNull(SigningTextDraftReducer.editingBounds(typing, shown))
        assertEquals(element.placement.xPercent, bounds.left, 0.0001f)
        assertEquals(element.placement.widthPercent, bounds.width, 0.0001f)
        assertEquals(height, bounds.height, 0.0001f)
        assertEquals(0.4f, bounds.center.y, 0.0001f)
    }

    @Test
    fun `the page keeps an edited element as typed, and nothing without a field or a point`() {
        val placed = checkNotNull(SigningElementsReducer.addText(editable(), "Berlin", TextStampKind.Text, aspect, point))
        val editing = type(checkNotNull(SigningTextDraftReducer.open(placed, StampTextRequest.Edit(placed.elements.single().id)) { "" }), "Hamburg an der Elbe")
        val shown = SigningTextDraftReducer.shown(editing, aspect)

        val bounds = checkNotNull(SigningTextDraftReducer.editingBounds(editing, shown))
        assertEquals(shown.elements.single().placement.widthPercent, bounds.width, 0.0001f)
        assertTrue("the edited text is wider", bounds.width > placed.elements.single().placement.widthPercent)

        assertNull(SigningTextDraftReducer.editingBounds(placed, placed))
        val stacked = checkNotNull(open(StampTextRequest.AddText()))
        assertNull(SigningTextDraftReducer.editingBounds(stacked, SigningTextDraftReducer.shown(stacked, aspect)))
    }

    private fun open(request: StampTextRequest, armed: SigningAddKind? = null) =
        SigningTextDraftReducer.open(editable().copy(armedTool = armed), request) { "19.10.2026" }

    private fun type(state: SignDocumentUiState, text: String) = SigningTextDraftReducer.type(state, text) ?: state

    private fun editable() = SignDocumentUiState(
        isLoading = false,
        pageCount = 1,
        opened = EditableRevision(0L, emptyList(), null, PageLayout.identity(20))
    )
}
