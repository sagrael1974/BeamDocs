package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tap-to-place on the reducer: a tool is armed and disarmed, an element lands where the page
 * was tapped - text starting there, a check mark centred on it - inside the page, and a
 * successful insertion puts the tool away.
 */
class SigningTapToPlaceTest {

    private val aspect: (String) -> Float = { 4f }

    @Test
    fun `a tool is armed, and tapping it again puts it away`() {
        val armed = checkNotNull(SigningElementsReducer.arm(editable(), SigningAddKind.Text))
        assertEquals(SigningAddKind.Text, armed.armedTool)

        val other = checkNotNull(SigningElementsReducer.arm(armed, SigningAddKind.Date))
        assertEquals(SigningAddKind.Date, other.armedTool)

        assertNull(checkNotNull(SigningElementsReducer.arm(other, SigningAddKind.Date)).armedTool)
    }

    @Test
    fun `arming a tool clears the selection, so its toolbar goes`() {
        val selected = checkNotNull(SigningElementsReducer.addText(editable(), "Berlin", TextStampKind.Text, aspect))
        assertEquals(selected.elements.single().id, selected.selectedElementId)

        val armed = checkNotNull(SigningElementsReducer.arm(selected, SigningAddKind.Date))

        assertEquals(SigningAddKind.Date, armed.armedTool)
        assertNull(armed.selectedElementId)
    }

    @Test
    fun `selecting an element puts the armed tool away, clearing the selection keeps it`() {
        val placed = checkNotNull(SigningElementsReducer.addText(editable(), "Berlin", TextStampKind.Text, aspect))
        val id = placed.elements.single().id
        val armed = checkNotNull(SigningElementsReducer.arm(placed, SigningAddKind.Text))

        assertNull(checkNotNull(SigningElementsReducer.select(armed, id)).armedTool)

        val both = placed.copy(armedTool = SigningAddKind.Text)
        assertEquals(SigningAddKind.Text, checkNotNull(SigningElementsReducer.select(both, null)).armedTool)
    }

    @Test
    fun `nothing is armed once the page is full`() {
        var full = editable()
        repeat(StampLimits.MAX_ADDED_PER_PAGE) { full = checkNotNull(SigningElementsReducer.addText(full, "Line $it", TextStampKind.Text, aspect)) }

        assertNull(SigningElementsReducer.arm(full, SigningAddKind.CheckMark))
    }

    @Test
    fun `text starts at the tapped point, centred on it vertically`() {
        val state = armed(SigningAddKind.Text)

        val placed = checkNotNull(
            SigningElementsReducer.addText(state, "Jan Kowalski", TextStampKind.Text, aspect, PagePoint(0.2f, 0.4f))
        )

        val element = placed.elements.single()
        val height = SignatureScalePolicy.heightPercent(element.placement.widthPercent, element.aspectRatio, state.currentPageAspectRatio)
        assertEquals(0.2f, element.placement.xPercent, 0.0001f)
        assertEquals(0.4f, element.placement.yPercent + height / 2, 0.0001f)
        assertEquals(state.currentPageIndex, element.placement.pageIndex)
        assertTrue(element.placement.isUserPositioned)
        assertEquals(element.id, placed.selectedElementId)
    }

    @Test
    fun `a check mark is centred on the tapped point`() {
        val state = armed(SigningAddKind.CheckMark)

        val placed = checkNotNull(
            SigningElementsReducer.addText(state, TextStampSpec.CHECK_MARK, TextStampKind.Check, aspect, PagePoint(0.5f, 0.5f))
        )

        val box = placed.elements.single().placement
        val height = SignatureScalePolicy.heightPercent(box.widthPercent, 4f, state.currentPageAspectRatio)
        assertEquals(0.5f, box.xPercent + box.widthPercent / 2, 0.0001f)
        assertEquals(0.5f, box.yPercent + height / 2, 0.0001f)
    }

    @Test
    fun `a tap at the page edge still places the element wholly on the page`() {
        val placed = checkNotNull(
            SigningElementsReducer.addText(armed(SigningAddKind.Text), "Jan Kowalski", TextStampKind.Text, aspect, PagePoint(0.99f, 0.995f))
        )

        val box = placed.elements.single().placement
        val height = SignatureScalePolicy.heightPercent(box.widthPercent, 4f, placed.currentPageAspectRatio)
        assertTrue("right edge ${box.xPercent + box.widthPercent}", box.xPercent + box.widthPercent <= 1f + 0.0001f)
        assertTrue("bottom edge ${box.yPercent + height}", box.yPercent + height <= 1f + 0.0001f)
    }

    @Test
    fun `a successful insertion puts the tool away, a refused one keeps it`() {
        val state = armed(SigningAddKind.Text)

        assertNull(SigningElementsReducer.addText(state, "   ", TextStampKind.Text, aspect, PagePoint(0.2f, 0.2f)))
        val placed = checkNotNull(SigningElementsReducer.addText(state, "Berlin", TextStampKind.Text, aspect, PagePoint(0.2f, 0.2f)))

        assertNull(placed.armedTool)
    }

    @Test
    fun `without a point an addition still stacks above the signature`() {
        val signature = SigningElement(
            id = 1L,
            content = StampContent.Signature("files/default.png"),
            placement = SignaturePlacement(pageIndex = 0, xPercent = 0.3f, yPercent = 0.7f, widthPercent = 0.36f),
            aspectRatio = 4f
        )
        val state = editable().copy(elements = listOf(signature), nextElementId = 2L)

        val placed = checkNotNull(SigningElementsReducer.addText(state, "Berlin", TextStampKind.Text, aspect))

        val text = placed.elements.last().placement
        assertEquals(0.3f, text.xPercent, 0.0001f)
        assertTrue("text at ${text.yPercent} not above the signature", text.yPercent < 0.7f)
    }

    private fun armed(kind: SigningAddKind) = checkNotNull(SigningElementsReducer.arm(editable(), kind))

    private fun editable() = SignDocumentUiState(
        isLoading = false,
        pageCount = 1,
        opened = EditableRevision(0L, emptyList(), null, PageLayout.identity(20))
    )
}
