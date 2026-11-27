package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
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
 * What the host's tool bar, the page and the top row reach through the session: a tool is
 * armed and a tap on the page adds with it there, only for a loaded, editable session under
 * the limits; closing is the exit decision's ([SigningExitTest]), and an open text field
 * holds the tools and Save until it is done.
 */
class SignDocumentSessionTest {

    private val calls = mutableListOf<String>()

    @Test
    fun `a tool is armed through the session`() {
        session(editable()).armTool(SigningAddKind.Date)

        assertEquals(listOf("arm Date"), calls)
    }

    @Test
    fun `a tap on the page adds with the armed tool where it landed`() {
        val point = PagePoint(0.25f, 0.5f)

        session(editable().copy(armedTool = SigningAddKind.Text)).onPageTap(point)
        session(editable().copy(armedTool = SigningAddKind.Date)).onPageTap(point)
        session(editable().copy(armedTool = SigningAddKind.CheckMark)).onPageTap(point)

        assertEquals(
            listOf("open ${StampTextRequest.AddText(point)}", "open ${StampTextRequest.AddDate(point)}", "check $point"),
            calls
        )
    }

    @Test
    fun `a tap on the page without an armed tool clears the selection`() {
        session(editable()).onPageTap(PagePoint(0.5f, 0.5f))

        assertEquals(listOf("clear selection"), calls)
    }

    @Test
    fun `an armed tool can be put away even at the limit`() {
        session(fullPage().copy(armedTool = SigningAddKind.Text)).armTool(SigningAddKind.Text)

        assertEquals(listOf("arm Text"), calls)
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
        assertNoTools(fullPage())
    }

    @Test
    fun `closing goes through the exit decision, whatever the session holds`() {
        session(editable()).close()
        session(editable().copy(isSaving = true)).close()
        session(typing()).close()

        assertEquals(listOf("close", "close", "close"), calls)
    }

    @Test
    fun `while a new text is typed a tap on the page moves it, and adds nothing`() {
        val point = PagePoint(0.6f, 0.7f)
        val typing = editable().copy(
            armedTool = SigningAddKind.Text,
            textDraft = SigningTextDraft(SigningTextDraft.Target.New(PagePoint(0.1f, 0.1f)), TextStampKind.Text, "Jan")
        )

        session(typing).onPageTap(point)
        session(typing.copy(textDraft = typing.textDraft?.copy(target = SigningTextDraft.Target.Existing(1L))))
            .onPageTap(point)

        assertEquals(listOf("move $point"), calls)
    }

    @Test
    fun `an open text field turns the tools and Save off`() {
        val session = session(typing())

        assertTrue(session.isEditingText)
        assertFalse("Save before Done", session.canSave)
        assertFalse("tools while typing", session.canAddElement)
        assertFalse(session(changed()).isEditingText)
    }

    @Test
    fun `save is offered only for a changed session`() {
        assertFalse(session(editable()).canSave)
        assertTrue(session(changed()).canSave)
        assertFalse(session(changed().copy(isSaving = true)).canSave)
    }

    private fun typing() = changed().copy(
        textDraft = SigningTextDraft(SigningTextDraft.Target.New(null), TextStampKind.Text, "Jan")
    )

    private fun changed() = editable().copy(
        elements = listOf(
            SigningElement(
                id = 1L,
                content = StampContent.Text("Jan Kowalski", TextStampKind.Text),
                placement = SignaturePlacement(pageIndex = 0, xPercent = 0.1f, yPercent = 0.1f, widthPercent = 0.2f),
                aspectRatio = 4f
            )
        )
    )

    private fun assertNoTools(state: SignDocumentUiState) {
        val session = session(state)
        assertFalse("tools on for $state", session.canAddElement)
        SigningAddKind.entries.forEach(session::armTool)
        // An armed tool on a session that cannot add places nothing: the tap only deselects.
        session(state.copy(armedTool = SigningAddKind.CheckMark)).onPageTap(PagePoint(0.5f, 0.5f))
        assertEquals("added $calls", listOf("clear selection"), calls)
        calls.clear()
    }

    private fun fullPage() = editable().copy(
        elements = (0 until StampLimits.MAX_ADDED_PER_PAGE).map { index ->
            SigningElement(
                id = index + 1L,
                content = StampContent.Text("Item $index", TextStampKind.Text),
                placement = SignaturePlacement(pageIndex = 0, xPercent = 0.1f, yPercent = 0.1f, widthPercent = 0.2f),
                aspectRatio = 4f
            )
        }
    )

    private fun editable() = SignDocumentUiState(
        isLoading = false,
        pageCount = 1,
        opened = EditableRevision(0L, emptyList(), null, PageLayout.identity(20))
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
            onArm = { kind -> calls += "arm $kind" },
            onClearSelection = { calls += "clear selection" },
            onAddCheckMark = { point -> calls += "check $point" },
            textDraft = SigningTextDraftActions(
                onOpen = { request -> calls += "open $request" },
                onTextChange = { text -> calls += "type $text" },
                onMove = { point -> calls += "move $point" },
                onApply = { calls += "apply" },
                onCancel = { calls += "cancel draft" }
            ),
            textPreview = { null }
        ),
        onPageAspectRatio = {},
        pageChanged = {},
        onSave = { calls += "save" },
        exit = SigningExitActions(
            onClose = { calls += "close" },
            onSave = { calls += "exit save" },
            onDiscard = { calls += "discard" },
            onKeepEditing = { calls += "keep editing" }
        ),
        onCancel = { calls += "cancel" },
        onSetPromoteOnSave = {},
        selectionAnchor = SigningSelectionAnchor()
    )
}
