package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the host's tool bar and top row reach through the session: the tools add only to a
 * loaded, editable session under the limits, and closing aborts a save in flight instead
 * of leaving.
 */
class SignDocumentSessionTest {

    private val calls = mutableListOf<String>()

    @Test
    fun `the tools open the text dialog for text and date and place a check mark at once`() {
        val session = session(editable())

        session.addElement(SigningAddKind.Text)
        session.addElement(SigningAddKind.Date)
        session.addElement(SigningAddKind.CheckMark)

        assertEquals(listOf("dialog AddText", "dialog AddDate", "check"), calls)
    }

    @Test
    fun `the tools add nothing before the session has loaded`() {
        assertNoTools(SignDocumentUiState())
    }

    @Test
    fun `the tools add nothing to a document that cannot be edited`() {
        assertNoTools(editable().copy(unavailableReason = SigningUnavailableReason.Unreadable, opened = null))
    }

    @Test
    fun `the tools add nothing while a save runs or after it completed`() {
        assertNoTools(editable().copy(isSaving = true))
        assertNoTools(editable().copy(saveCompleted = true))
    }

    @Test
    fun `the tools add nothing once the page is full`() {
        val full = (0 until StampLimits.MAX_ADDED_PER_PAGE).map { index ->
            SigningElement(
                id = index + 1L,
                content = StampContent.Text("Item $index", TextStampKind.Text),
                placement = SignaturePlacement(pageIndex = 0, xPercent = 0.1f, yPercent = 0.1f, widthPercent = 0.2f),
                aspectRatio = 4f
            )
        }
        assertNoTools(editable().copy(elements = full))
    }

    @Test
    fun `closing leaves the session, or aborts the save in flight`() {
        session(editable()).close()
        session(editable().copy(isSaving = true)).close()

        assertEquals(listOf("cancel", "cancel save"), calls)
    }

    @Test
    fun `save is offered only for a changed session`() {
        assertFalse(session(editable()).canSave)
        val changed = editable().copy(
            elements = listOf(
                SigningElement(
                    id = 1L,
                    content = StampContent.Text("Jan Kowalski", TextStampKind.Text),
                    placement = SignaturePlacement(pageIndex = 0, xPercent = 0.1f, yPercent = 0.1f, widthPercent = 0.2f),
                    aspectRatio = 4f
                )
            )
        )
        assertTrue(session(changed).canSave)
        assertFalse(session(changed.copy(isSaving = true)).canSave)
    }

    private fun assertNoTools(state: SignDocumentUiState) {
        val session = session(state)
        assertFalse("tools on for $state", session.canAddElement)
        SigningAddKind.entries.forEach(session::addElement)
        assertTrue("added $calls", calls.isEmpty())
    }

    private fun editable() = SignDocumentUiState(
        isLoading = false,
        pageCount = 1,
        opened = EditableRevision(0L, emptyList(), null)
    )

    private fun session(state: SignDocumentUiState) = SignDocumentSession(
        state = state,
        onDrawSignature = {},
        onUseSavedSignature = {},
        onScanSignature = {},
        onPickSignature = {},
        elements = SigningSessionElements(
            actions = SigningElementActions(onSelect = {}, onPlace = { _, _ -> }, onMove = { _, _ -> }, onResize = { _, _ -> }),
            onRemove = {},
            onAddCheckMark = { calls += "check" },
            onOpenTextDialog = { request -> calls += "dialog ${request::class.simpleName}" },
            textPreview = { null }
        ),
        onPageAspectRatio = {},
        pageChanged = {},
        onSave = { calls += "save" },
        onCancelSave = { calls += "cancel save" },
        onCancel = { calls += "cancel" },
        onSetPromoteOnSave = {}
    )
}
