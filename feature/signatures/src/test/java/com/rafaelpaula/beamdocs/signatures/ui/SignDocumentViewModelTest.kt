package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.policy.ResizeFactor
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signatures.usecase.DetectSignatureFieldUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionResult
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveDocumentRevisionResult
import com.rafaelpaula.beamdocs.signatures.usecase.SaveDocumentRevisionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureRequest
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureResult
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.TextStampImageUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.check
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SignDocumentViewModelTest {
    private val loadSigningSessionUseCase: LoadSigningSessionUseCase = mock()
    private val detectSignatureFieldUseCase: DetectSignatureFieldUseCase = mock()
    private val selectSigningSignatureUseCase: SelectSigningSignatureUseCase = mock()
    private val saveDocumentRevisionUseCase: SaveDocumentRevisionUseCase = mock()
    private val savedSignatureRepository: SavedSignatureRepository = mock()
    private val stringResourceProvider: StringResourceProvider = mock()

    private val document = DocumentItem(
        id = 7L,
        fileName = "Contract.pdf",
        fileUri = "secure/source.pdf",
        thumbnailUri = null,
        createdAt = 1_000L,
        pageCount = 20,
        requiresSignature = true
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        whenever(stringResourceProvider.getString(any())).thenReturn("")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() =
        SignDocumentViewModel(
            loadSigningSessionUseCase = loadSigningSessionUseCase,
            detectSignatureFieldUseCase = detectSignatureFieldUseCase,
            selectSigningSignatureUseCase = selectSigningSignatureUseCase,
            saveDocumentRevisionUseCase = saveDocumentRevisionUseCase,
            savedSignatureRepository = savedSignatureRepository,
            stringResourceProvider = stringResourceProvider,
            textStampImages = TextStampImageUseCase(measurer = { text -> text.length.toFloat() }, previewRenderer = { ByteArray(0) }),
            clock = SystemDefaultZoneClock
        )

    private fun loadSuccess(
        currentPageIndex: Int = 19,
        revision: EditableRevision = EditableRevision(0L, emptyList(), null, PageLayout.identity(20)),
        signatureInk: Bitmap? = null
    ) = LoadSigningSessionResult.Success(
        document = document,
        revision = revision,
        signaturePreview = signatureInk,
        hasSavedSignature = false,
        unavailableReason = null,
        pageCount = 20,
        currentPageIndex = currentPageIndex
    )

    @Test
    fun `default page is the last page for a multi-page document`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()

        vm.load(7L, SessionKey)

        assertEquals(19, vm.uiState.value.currentPageIndex)
        assertEquals(20, vm.uiState.value.pageCount)
    }

    @Test
    fun `detail entry signs on the viewed page without a forced last-page jump`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()

        vm.load(7L, SessionKey, initialPageIndex = 5)

        // v2.3 "sign where you are": stays on the entry page, no scroll to the last page.
        assertEquals(5, vm.uiState.value.currentPageIndex)
    }

    @Test
    fun `the signature stays on the page it was placed on`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))
        vm.elements.place(signature(vm).id, signature(vm).placement.copy(xPercent = 0.5f))

        vm.elements.onPageChanged(5)

        assertEquals(5, vm.uiState.value.currentPageIndex)
        assertEquals(19, signature(vm).placement.pageIndex)
        assertEquals(0.5f, signature(vm).placement.xPercent, 0.0001f)
    }

    @Test
    fun `placement update clamps signature width to allowed gesture range`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))

        vm.elements.place(signature(vm).id, signature(vm).placement.copy(widthPercent = 0.9f))

        assertEquals(0.62f, signature(vm).placement.widthPercent, 0.0001f)
    }

    @Test
    fun `save stamps the signature on the page it was placed on`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(selectSigningSignatureUseCase(SelectSigningSignatureRequest.Saved))
            .thenReturn(
                SelectSigningSignatureResult.Selected(
                    signature = SignatureItem("files/default.png", 1L),
                    preview = mock<Bitmap>(),
                    isTransient = false
                )
            )
        savesSucceed()

        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.onPageChanged(12)
        vm.useSavedSignature()
        vm.elements.onPageChanged(3)

        vm.save()

        vm.save()
        verify(saveDocumentRevisionUseCase, times(1)).invoke(
            eq(7L),
            any(),
            check { elements ->
                val signature = elements.single()
                assertEquals(StampContent.Signature("files/default.png"), signature.content)
                assertEquals(12, signature.placement.pageIndex)
            }
        )
        assertTrue(vm.uiState.value.saveCompleted)
        assertEquals(SignDocumentEvent.RevisionSaved(7L), vm.events.first())
    }

    @Test
    fun `a session without a signature saves its text against the revision it opened`() = runTest {
        val opened = EditableRevision(3L, emptyList(), null, PageLayout.identity(20))
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess(revision = opened))
        savesSucceed()
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)

        vm.save()

        verify(saveDocumentRevisionUseCase).invoke(
            eq(7L),
            check { assertEquals(3L, it.revision) },
            check { elements ->
                assertEquals(listOf(StampContent.Text("Jan Kowalski", TextStampKind.Text)), elements.map { it.content })
            }
        )
        assertEquals(SignDocumentEvent.RevisionSaved(7L), vm.events.first())
    }

    @Test
    fun `a saved revision reopens with its elements where they were saved`() = runTest {
        val ink = signaturePreview(width = 400, height = 100)
        val opened = EditableRevision(2L, listOf(committedSignature, committedText), null, PageLayout.identity(20))
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess(revision = opened, signatureInk = ink))
        whenever(detectSignatureFieldUseCase(any(), any())).thenReturn(
            SignatureFieldSuggestion(xPercent = 0.4f, yPercent = 0.8f, widthPercent = 0.3f, pageIndex = 19)
        )
        val vm = viewModel()

        vm.load(7L, SessionKey)

        val state = vm.uiState.value
        assertEquals(listOf(4L, 9L), state.elements.map { it.id })
        assertEquals(committedSignature.placement.xPercent, signature(vm).placement.xPercent, 0.0001f)
        assertTrue(ink === state.signaturePreview)
        assertEquals(COMMITTED_REF, state.signaturePath)
        assertFalse(state.signatureIsTransient)
        assertNull(state.selectedElementId)
        assertEquals(10L, state.nextElementId)
        // A committed signature was placed deliberately: neither a detected field nor the
        // page's aspect moves or re-sizes it.
        vm.elements.onPageAspectRatio(0.5f)
        assertEquals(committedSignature.placement.widthPercent, signature(vm).placement.widthPercent, 0.0001f)
        assertFalse(state.foundSignatureField)
    }

    @Test
    fun `saving a reopened revision without changes saves nothing and stays in the session`() = runTest {
        val opened = EditableRevision(2L, listOf(committedText), null, PageLayout.identity(20))
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess(revision = opened))
        whenever(saveDocumentRevisionUseCase(any(), any(), any())).thenReturn(SaveDocumentRevisionResult.Unchanged)
        val vm = viewModel()
        vm.load(7L, SessionKey)

        vm.save()

        verify(saveDocumentRevisionUseCase).invoke(
            eq(7L),
            check { baseline -> assertEquals(baseline.elements, vm.uiState.value.revisionElements()) },
            check { elements -> assertEquals(listOf(9L), elements.map { it.id }) }
        )
        assertFalse(vm.uiState.value.saveCompleted)
        assertFalse(vm.uiState.value.isSaving)
    }

    @Test
    fun `save applies only while the elements differ from the opened revision`() = runTest {
        val opened = EditableRevision(2L, listOf(committedText), null, PageLayout.identity(20))
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess(revision = opened))
        val vm = viewModel()
        vm.load(7L, SessionKey)
        assertFalse("unchanged session offers Save", vm.uiState.value.canSave)

        vm.elements.addText("Jan Kowalski", TextStampKind.Text)
        assertTrue("changed session withholds Save", vm.uiState.value.canSave)

        vm.elements.remove(vm.uiState.value.elements.last().id)
        assertFalse("session back at the opened revision offers Save", vm.uiState.value.canSave)
    }

    @Test
    fun `a document that cannot be edited never offers Save`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(
            loadSuccess().copy(revision = null, unavailableReason = SigningUnavailableReason.Unreadable)
        )
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)

        assertFalse(vm.uiState.value.canSave)
    }

    @Test
    fun `removing every element saves an empty revision`() = runTest {
        val opened = EditableRevision(2L, listOf(committedText), null, PageLayout.identity(20))
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess(revision = opened))
        savesSucceed()
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.remove(9L)

        vm.save()

        verify(saveDocumentRevisionUseCase).invoke(eq(7L), any(), check { assertTrue(it.isEmpty()) })
        assertEquals(SignDocumentEvent.RevisionSaved(7L), vm.events.first())
    }

    @Test
    fun `a refused save keeps the session so it can be saved again`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(stringResourceProvider.getString(any())).thenReturn("failed")
        whenever(saveDocumentRevisionUseCase(any(), any(), any()))
            .thenReturn(SaveDocumentRevisionResult.Failed(RevisionSaveOutcome.Stale))
            .thenReturn(SaveDocumentRevisionResult.Failed(RevisionSaveOutcome.SaveFailed))
            .thenReturn(SaveDocumentRevisionResult.Saved(1L, document))
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)
        val elements = vm.uiState.value.elements

        vm.save()
        assertEquals(SignDocumentEvent.ShowError("failed"), vm.events.first())
        vm.save()
        assertEquals(SignDocumentEvent.ShowError("failed"), vm.events.first())

        assertEquals(elements, vm.uiState.value.elements)
        assertFalse(vm.uiState.value.isSaving)
        assertFalse(vm.uiState.value.saveCompleted)
        vm.save()
        assertEquals(SignDocumentEvent.RevisionSaved(7L), vm.events.first())
        verify(saveDocumentRevisionUseCase, times(3)).invoke(any(), any(), any())
    }

    @Test
    fun `a stale save says the document changed instead of the generic failure`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(stringResourceProvider.getString(R.string.fill_sign_error_stale)).thenReturn("stale")
        whenever(stringResourceProvider.getString(R.string.fill_sign_error_save)).thenReturn("failed")
        whenever(saveDocumentRevisionUseCase(any(), any(), any()))
            .thenReturn(SaveDocumentRevisionResult.Failed(RevisionSaveOutcome.Stale))
            .thenReturn(SaveDocumentRevisionResult.Failed(RevisionSaveOutcome.SaveFailed))
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)

        vm.save()
        assertEquals(SignDocumentEvent.ShowError("stale"), vm.events.first())
        vm.save()
        assertEquals(SignDocumentEvent.ShowError("failed"), vm.events.first())
    }

    @Test
    fun `a cancelled save leaves the session editable`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(saveDocumentRevisionUseCase(any(), any(), any())).doSuspendableAnswer { awaitCancellation() }
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)
        vm.save()
        assertTrue(vm.uiState.value.isSaving)

        vm.cancelSave()

        assertFalse(vm.uiState.value.isSaving)
        assertFalse(vm.uiState.value.saveCompleted)
        assertEquals(1, vm.uiState.value.elements.size)
    }

    @Test
    fun `leaving an unchanged session goes back without asking`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)

        vm.requestExit()

        assertFalse(vm.uiState.value.confirmingExit)
        assertEquals(SignDocumentEvent.NavigateBack, vm.events.first())
    }

    @Test
    fun `the exit question's Save applies the typed field, saves it and leaves only on success`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        savesSucceed()
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)
        vm.typeIntoNewField("Anna")

        vm.requestExit()
        assertTrue(vm.uiState.value.confirmingExit)
        vm.saveAndExit()

        verify(saveDocumentRevisionUseCase).invoke(
            eq(7L),
            any(),
            check { elements -> assertEquals(listOf("Jan Kowalski", "Anna"), elements.map { (it.content as StampContent.Text).text }) }
        )
        assertEquals(SignDocumentEvent.RevisionSaved(7L), vm.events.first())
    }

    @Test
    fun `a failed exit save stays in the editor with its changes to retry`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(stringResourceProvider.getString(any())).thenReturn("failed")
        whenever(saveDocumentRevisionUseCase(any(), any(), any()))
            .thenReturn(SaveDocumentRevisionResult.Failed(RevisionSaveOutcome.SaveFailed))
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)

        vm.requestExit()
        vm.saveAndExit()

        assertEquals(SignDocumentEvent.ShowError("failed"), vm.events.first())
        assertFalse(vm.uiState.value.confirmingExit)
        assertTrue(vm.uiState.value.canSave)
        assertEquals(1, vm.uiState.value.elements.size)
    }

    @Test
    fun `discarding leaves without saving`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)
        vm.typeIntoNewField("Anna")

        vm.requestExit()
        vm.discardAndExit()

        assertEquals(SignDocumentEvent.NavigateBack, vm.events.first())
        assertNull(vm.uiState.value.textDraft)
        assertFalse(vm.uiState.value.confirmingExit)
        verify(saveDocumentRevisionUseCase, never()).invoke(any(), any(), any())
    }

    @Test
    fun `a rotation keeps the exit question, the typed field and the changes`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)
        vm.typeIntoNewField("Anna")
        vm.requestExit()
        val asking = vm.uiState.value

        // The recreated activity composes the session again under the same key.
        vm.load(7L, SessionKey)

        assertEquals(asking, vm.uiState.value)
        assertTrue(vm.uiState.value.confirmingExit)
        assertEquals("Anna", vm.uiState.value.textDraft?.text)
        vm.keepEditing()
        assertFalse(vm.uiState.value.confirmingExit)
        assertEquals("Anna", vm.uiState.value.textDraft?.text)
    }

    @Test
    fun `an unavailable document opens no revision and cannot be saved`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(
            loadSuccess().copy(revision = null, unavailableReason = SigningUnavailableReason.Unreadable)
        )
        val vm = viewModel()
        vm.load(7L, SessionKey)

        vm.save()

        assertTrue(vm.uiState.value.elements.isEmpty())
        verify(saveDocumentRevisionUseCase, never()).invoke(any(), any(), any())
    }

    @Test
    fun `entering does not put the saved default signature on the page`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess().copy(hasSavedSignature = true))
        val vm = viewModel()

        vm.load(7L, SessionKey)

        assertTrue(vm.uiState.value.hasSavedSignature)
        assertTrue(vm.uiState.value.elements.isEmpty())
        assertNull(vm.uiState.value.signaturePreview)
    }

    @Test
    fun `save passes text, date and check mark beside the signature in stacking order`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(selectSigningSignatureUseCase(SelectSigningSignatureRequest.Saved))
            .thenReturn(
                SelectSigningSignatureResult.Selected(
                    signature = SignatureItem("files/default.png", 1L),
                    preview = mock<Bitmap>(),
                    isTransient = false
                )
            )
        savesSucceed()

        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature()
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)
        vm.elements.addText("17.10.2026", TextStampKind.Date)
        vm.elements.addText(TextStampSpec.CHECK_MARK, TextStampKind.Check)

        vm.save()

        verify(saveDocumentRevisionUseCase).invoke(
            eq(7L),
            any(),
            check { stamps ->
                assertEquals(
                    listOf(
                        StampContent.Signature("files/default.png"),
                        StampContent.Text("Jan Kowalski", TextStampKind.Text),
                        StampContent.Text("17.10.2026", TextStampKind.Date),
                        StampContent.Text(TextStampSpec.CHECK_MARK, TextStampKind.Check)
                    ),
                    stamps.map { it.content }
                )
                assertEquals(vm.uiState.value.elements.map { it.placement }, stamps.map { it.placement })
                assertTrue(stamps.all { it.placement.pageIndex == 19 })
            }
        )
    }

    @Test
    fun `scanning in the signing screen keeps a transient and does not mark a saved signature`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(selectSigningSignatureUseCase(any())).thenReturn(
            SelectSigningSignatureResult.Selected(
                signature = SignatureItem("cache/transient.png", 1L),
                preview = mock<Bitmap>(),
                isTransient = true
            )
        )
        val vm = viewModel()
        vm.load(7L, SessionKey)

        vm.saveSignatureFromImage(mock<OperationalUri>())

        assertEquals("cache/transient.png", vm.uiState.value.signaturePath)
        assertTrue(vm.uiState.value.signatureIsTransient)
        // The saved default is untouched, so the "use saved" affordance stays off.
        assertFalse(vm.uiState.value.hasSavedSignature)
    }

    @Test
    fun `checking keep-signature during placement promotes the transient on save`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(selectSigningSignatureUseCase(any())).thenReturn(
            SelectSigningSignatureResult.Selected(
                signature = SignatureItem("cache/transient.png", 1L),
                preview = mock<Bitmap>(),
                isTransient = true
            )
        )
        savesSucceed()
        whenever(savedSignatureRepository.promoteToDefault(any()))
            .thenReturn(SignatureItem("files/default.png", 2L))

        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.saveSignatureFromImage(mock<OperationalUri>())
        // A one-off is active, so the placement-phase checkbox is offered.
        assertTrue(vm.uiState.value.canPromoteSignature)

        // Opt in during placement, then save.
        vm.setPromoteSignatureOnSave(true)
        vm.save()

        // The terminal event names the saved document; promotion already happened.
        assertEquals(SignDocumentEvent.RevisionSaved(7L), vm.events.first())

        verify(savedSignatureRepository).promoteToDefault(SignatureItem("cache/transient.png", 1L))
        assertTrue(vm.uiState.value.hasSavedSignature)
        assertFalse(vm.uiState.value.signatureIsTransient)
        assertEquals("files/default.png", vm.uiState.value.signaturePath)
        assertEquals(StampContent.Signature("files/default.png"), signature(vm).content)
    }

    @Test
    fun `leaving keep-signature unchecked does not promote the transient`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(selectSigningSignatureUseCase(any())).thenReturn(
            SelectSigningSignatureResult.Selected(
                signature = SignatureItem("cache/transient.png", 1L),
                preview = mock<Bitmap>(),
                isTransient = true
            )
        )
        savesSucceed()

        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.saveSignatureFromImage(mock<OperationalUri>())
        vm.save()

        vm.events.first() as SignDocumentEvent.RevisionSaved
        verify(savedSignatureRepository, never()).promoteToDefault(any())
        assertTrue(vm.uiState.value.signatureIsTransient)
    }

    @Test
    fun `the same session loading again after recreation keeps the one-off signature`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        selectOneOffSignature()
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.saveSignatureFromImage(mock<OperationalUri>())
        vm.setPromoteSignatureOnSave(true)
        vm.elements.addText("Jan Kowalski", TextStampKind.Text)
        val elements = vm.uiState.value.elements

        // Rotation recreates the activity; the session composes again with its saved key.
        vm.load(7L, SessionKey)

        assertEquals(elements, vm.uiState.value.elements)
        assertNotNull(vm.uiState.value.signaturePreview)
        assertEquals("cache/transient.png", vm.uiState.value.signaturePath)
        assertTrue(vm.uiState.value.signatureIsTransient)
        assertTrue(vm.uiState.value.promoteSignatureOnSave)
        verify(savedSignatureRepository, times(1)).clearTransient()
        verify(loadSigningSessionUseCase, times(1)).invoke(7L)
    }

    @Test
    fun `signing again with a new session drops the one-off signature`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        selectOneOffSignature()
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.saveSignatureFromImage(mock<OperationalUri>())

        vm.load(7L, "session-2")

        assertTrue(vm.uiState.value.elements.isEmpty())
        assertNull(vm.uiState.value.signaturePreview)
        assertFalse(vm.uiState.value.signatureIsTransient)
        verify(savedSignatureRepository, times(2)).clearTransient()
    }

    @Test
    fun `a signature chosen on the detected field's page lands on the field`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(detectSignatureFieldUseCase(any(), any())).thenReturn(
            SignatureFieldSuggestion(xPercent = 0.4f, yPercent = 0.8f, widthPercent = 0.3f, pageIndex = 19)
        )
        val vm = viewModel()
        vm.load(7L, SessionKey)

        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))

        assertEquals(19, vm.uiState.value.currentPageIndex)
        assertEquals(0.4f, signature(vm).placement.xPercent, 0.0001f)
        assertTrue(vm.uiState.value.foundSignatureField)
    }

    @Test
    fun `a detected field on another page neither moves the signature nor the page`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(detectSignatureFieldUseCase(any(), any())).thenReturn(
            SignatureFieldSuggestion(xPercent = 0.4f, yPercent = 0.8f, widthPercent = 0.3f, pageIndex = 3)
        )
        val vm = viewModel()
        vm.load(7L, SessionKey)

        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))

        assertEquals(19, vm.uiState.value.currentPageIndex)
        assertEquals(19, signature(vm).placement.pageIndex)
        assertFalse(vm.uiState.value.foundSignatureField)
    }

    @Test
    fun `does not steal control when the user already moved`() = runTest {
        val gate = CompletableDeferred<Unit>()
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(detectSignatureFieldUseCase(any(), any())).doSuspendableAnswer {
            gate.await()
            SignatureFieldSuggestion(xPercent = 0.4f, yPercent = 0.8f, widthPercent = 0.3f, pageIndex = 19)
        }
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))
        vm.elements.place(signature(vm).id, signature(vm).placement.copy(xPercent = 0.2f))

        gate.complete(Unit)

        assertEquals(0.2f, signature(vm).placement.xPercent, 0.0001f)
        assertFalse(vm.uiState.value.foundSignatureField)
    }

    @Test
    fun `move signature shifts placement by the move step`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val preview = mock<Bitmap>()
        whenever(preview.width).thenReturn(300)
        whenever(preview.height).thenReturn(100)
        whenever(selectSigningSignatureUseCase(SelectSigningSignatureRequest.Saved)).thenReturn(
            SelectSigningSignatureResult.Selected(
                signature = SignatureItem("files/default.png", 1L),
                preview = preview,
                isTransient = false
            )
        )
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature()
        val id = signature(vm).id
        vm.elements.place(id, signature(vm).placement.copy(xPercent = 0.4f, yPercent = 0.5f))

        vm.elements.move(id, SignatureNudgeDirection.Right)

        assertEquals(0.4f + SignatureScalePolicy.MOVE_STEP_PERCENT, signature(vm).placement.xPercent, 0.0001f)
        assertEquals(0.5f, signature(vm).placement.yPercent, 0.0001f)
    }

    @Test
    fun `a move for an element that is not there changes nothing`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        val before = vm.uiState.value

        vm.elements.move(42L, SignatureNudgeDirection.Up)

        assertTrue(before === vm.uiState.value)
    }

    @Test
    fun `resize signature changes width by the resize step and clamps to range`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val preview = mock<Bitmap>()
        whenever(preview.width).thenReturn(300)
        whenever(preview.height).thenReturn(100)
        whenever(selectSigningSignatureUseCase(SelectSigningSignatureRequest.Saved)).thenReturn(
            SelectSigningSignatureResult.Selected(
                signature = SignatureItem("files/default.png", 1L),
                preview = preview,
                isTransient = false
            )
        )
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature()
        val id = signature(vm).id
        vm.elements.place(id, signature(vm).placement.copy(widthPercent = 0.3f))

        vm.elements.resize(id, ResizeFactor.Grow)
        assertEquals(0.3f * SignatureScalePolicy.RESIZE_FACTOR, signature(vm).placement.widthPercent, 0.0001f)

        // Shrinking past the minimum clamps to the policy floor.
        repeat(20) { vm.elements.resize(id, ResizeFactor.Shrink) }
        assertEquals(SignatureScalePolicy.MIN_WIDTH_PERCENT, signature(vm).placement.widthPercent, 0.0001f)
    }

    @Test
    fun `default size is driven by height once the signature is known`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        // Nothing is on the page before a signature is chosen.
        assertTrue(vm.uiState.value.elements.isEmpty())

        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))

        // 4:1 ink on the assumed A4 page: 5,5% of the page height.
        assertEquals(0.3111f, signature(vm).placement.widthPercent, 0.0001f)

        // A page with a different aspect ratio re-sizes it to the same target height.
        vm.elements.onPageAspectRatio(0.5f)
        assertEquals(0.44f, signature(vm).placement.widthPercent, 0.0001f)
    }

    @Test
    fun `tall ink no longer takes half the page`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)

        // The QA scribble: aspect 0,52 covered 49,8% of the page height at width 0,36.
        vm.useSavedSignature(preview = signaturePreview(width = 52, height = 100))

        val placement = signature(vm).placement
        val heightPercent = placement.widthPercent * A4_ASPECT_RATIO / 0.52f
        assertEquals(SignatureScalePolicy.MIN_WIDTH_PERCENT, placement.widthPercent, 0.0001f)
        assertTrue(heightPercent < SignatureScalePolicy.MAX_HEIGHT_PERCENT)
    }

    @Test
    fun `a placement the user positioned is never re-sized by the default`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))

        vm.elements.place(signature(vm).id, signature(vm).placement.copy(widthPercent = 0.5f))
        assertTrue(signature(vm).placement.isUserPositioned)

        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))
        vm.elements.onPageAspectRatio(0.5f)

        assertEquals(0.5f, signature(vm).placement.widthPercent, 0.0001f)
    }

    @Test
    fun `placement keeps a safe margin from the page edge`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))

        // The overlay clamps in pixel space and can hand back a flush-to-edge placement.
        vm.elements.place(signature(vm).id, signature(vm).placement.copy(xPercent = 0f, yPercent = 0f))

        assertEquals(SignatureScalePolicy.SAFE_MARGIN_PERCENT, signature(vm).placement.xPercent, 0.0001f)
        assertEquals(SignatureScalePolicy.SAFE_MARGIN_PERCENT, signature(vm).placement.yPercent, 0.0001f)
    }

    private suspend fun savesSucceed() {
        whenever(saveDocumentRevisionUseCase(any(), any(), any())).thenReturn(SaveDocumentRevisionResult.Saved(1L, document))
    }

    private fun signature(vm: SignDocumentViewModel): SigningElement = checkNotNull(vm.uiState.value.signatureElement)

    private fun SignDocumentViewModel.typeIntoNewField(text: String) {
        elements.openDraft(StampTextRequest.AddText(PagePoint(0.5f, 0.5f))) { "" }
        elements.typeDraft(text)
    }

    private fun signaturePreview(width: Int, height: Int): Bitmap = mock<Bitmap>().also {
        whenever(it.width).thenReturn(width)
        whenever(it.height).thenReturn(height)
    }

    private suspend fun SignDocumentViewModel.useSavedSignature(preview: Bitmap) {
        whenever(selectSigningSignatureUseCase(SelectSigningSignatureRequest.Saved)).thenReturn(
            SelectSigningSignatureResult.Selected(
                signature = SignatureItem("files/default.png", 1L),
                preview = preview,
                isTransient = false
            )
        )
        useSavedSignature()
    }

    private suspend fun selectOneOffSignature() {
        whenever(selectSigningSignatureUseCase(any())).thenReturn(
            SelectSigningSignatureResult.Selected(
                signature = SignatureItem("cache/transient.png", 1L),
                preview = mock<Bitmap>(),
                isTransient = true
            )
        )
    }

    private companion object {
        const val A4_ASPECT_RATIO = 0.7071f
        const val SessionKey = "session-1"
        const val COMMITTED_REF = "artifact:document_thumbnail:committed"

        // A committed signature and text, as the revision stored them: never positioned by hand.
        val committedSignature = RevisionElement(
            id = 4L,
            content = StampContent.Signature(COMMITTED_REF),
            placement = SignaturePlacement(pageIndex = 19, xPercent = 0.1f, yPercent = 0.7f, widthPercent = 0.2f),
            aspectRatio = 4f
        )
        val committedText = RevisionElement(
            id = 9L,
            content = StampContent.Text("Jan Kowalski", TextStampKind.Text),
            placement = SignaturePlacement(pageIndex = 2, xPercent = 0.3f, yPercent = 0.3f, widthPercent = 0.25f),
            aspectRatio = 5f
        )
    }
}
