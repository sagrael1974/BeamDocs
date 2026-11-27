package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Leaving the editor on the reducer: nothing to lose leaves at once, unsaved changes or typed
 * text ask first, and a save in flight is aborted instead. Save applies a valid field before
 * saving and returns to a field it cannot apply; Discard drops the changes and the field; Keep
 * editing keeps everything but the question.
 */
class SigningExitTest {

    private val aspect: (String) -> Float = { text -> 1f + text.length * 0.5f }
    private val point = PagePoint(0.3f, 0.6f)

    @Test
    fun `an unchanged session leaves without asking`() {
        // One instance each: the opened revision compares by identity.
        listOf(editable(), reopened()).forEach { unchanged ->
            assertEquals(SigningExitStep.Leave(unchanged), close(unchanged))
        }
    }

    @Test
    fun `changes ask before leaving, and keep everything they had`() {
        val changed = changed()

        assertEquals(SigningExitStep.Stay(changed.copy(confirmingExit = true)), close(changed))
    }

    @Test
    fun `text typed into an open field asks even without other changes`() {
        val typedNew = editable().copy(textDraft = newDraft("Anna"))
        val editedText = reopened().copy(textDraft = existingDraft(reopened(), "Anna Nowak"))

        assertTrue(asks(close(typedNew)))
        assertTrue(asks(close(editedText)))
    }

    @Test
    fun `an empty field or an unedited text alone has nothing to lose`() {
        listOf(
            editable().copy(textDraft = newDraft("")),
            editable().copy(textDraft = newDraft("   ")),
            reopened().copy(textDraft = existingDraft(reopened(), "Jan Kowalski"))
        ).forEach { state ->
            assertEquals(SigningExitStep.Leave(state), close(state))
        }
    }

    @Test
    fun `closing while a save runs aborts it instead of leaving or asking`() {
        assertEquals(SigningExitStep.AbortSave, close(changed().copy(isSaving = true)))
    }

    @Test
    fun `save applies a valid field first and saves it with the other changes`() {
        val asking = changed().copy(textDraft = newDraft("Anna"), confirmingExit = true)

        val step = SigningExitReducer.save(asking, aspect)

        val saved = (step as SigningExitStep.Save).state
        assertNull(saved.textDraft)
        assertFalse(saved.confirmingExit)
        assertEquals(listOf("Jan Kowalski", "Anna"), saved.texts())
        assertTrue(saved.canSave)
    }

    @Test
    fun `save returns to a field it cannot apply and saves nothing`() {
        val asking = changed().copy(textDraft = newDraft("  "), confirmingExit = true)

        val step = SigningExitReducer.save(asking, aspect)

        assertEquals(SigningExitStep.Stay(asking.copy(confirmingExit = false)), step)
    }

    @Test
    fun `save stays while the session still cannot save`() {
        val importing = changed().copy(isImportingSignature = true, confirmingExit = true)

        assertEquals(SigningExitStep.Stay(importing.copy(confirmingExit = false)), SigningExitReducer.save(importing, aspect))
    }

    @Test
    fun `save leaves when applying the field changed nothing`() {
        val unedited = reopened().copy(textDraft = existingDraft(reopened(), "Jan Kowalski"), confirmingExit = true)

        val left = (SigningExitReducer.save(unedited, aspect) as SigningExitStep.Leave).state

        assertNull(left.textDraft)
        assertFalse(left.confirmingExit)
        assertEquals(reopened().elements, left.elements)
    }

    @Test
    fun `discard drops the field and the question and leaves`() {
        val changed = changed()
        val asking = changed.copy(textDraft = newDraft("Anna"), confirmingExit = true)

        val step = SigningExitReducer.discard(asking)

        assertEquals(SigningExitStep.Leave(changed), step)
    }

    @Test
    fun `keep editing keeps the changes and the field`() {
        val typing = changed().copy(textDraft = newDraft("Anna"))

        assertEquals(SigningExitStep.Stay(typing), SigningExitReducer.keepEditing(typing.copy(confirmingExit = true)))
    }

    private fun close(state: SignDocumentUiState) = SigningExitReducer.close(state, aspect)

    private fun asks(step: SigningExitStep): Boolean = (step as? SigningExitStep.Stay)?.state?.confirmingExit == true

    private fun newDraft(text: String) = SigningTextDraft(SigningTextDraft.Target.New(point), TextStampKind.Text, text)

    private fun existingDraft(state: SignDocumentUiState, text: String) =
        SigningTextDraft(SigningTextDraft.Target.Existing(state.elements.single().id), TextStampKind.Text, text)

    private fun SignDocumentUiState.texts(): List<String> =
        elements.map { (it.content as StampContent.Text).text }

    // A session with one text added since it opened on an empty revision.
    private fun changed(): SignDocumentUiState =
        checkNotNull(SigningElementsReducer.addText(editable(), "Jan Kowalski", TextStampKind.Text, aspect))

    // A saved revision opened again: the text is committed, so the session has no changes.
    private fun reopened(): SignDocumentUiState {
        val withText = changed()
        return withText.copy(opened = EditableRevision(1L, withText.revisionElements(), null, PageLayout.identity(20)))
    }

    private fun editable() = SignDocumentUiState(
        isLoading = false,
        pageCount = 1,
        opened = EditableRevision(0L, emptyList(), null, PageLayout.identity(20))
    )
}
