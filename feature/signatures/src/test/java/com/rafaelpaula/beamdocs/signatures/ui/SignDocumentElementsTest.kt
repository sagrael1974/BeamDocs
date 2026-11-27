package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.policy.ResizeFactor
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signatures.policy.StampSizeBounds
import com.rafaelpaula.beamdocs.signatures.usecase.DetectSignatureFieldUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionResult
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveDocumentRevisionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureRequest
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureResult
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.TextStampImageUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * Several elements in the signing state, through the ViewModel. The signature is optional and is
 * one element on one page (R4a); text, dates and check marks need no signature.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SignDocumentElementsTest {
    private val loadSigningSessionUseCase: LoadSigningSessionUseCase = mock()
    private val detectSignatureFieldUseCase: DetectSignatureFieldUseCase = mock()
    private val selectSigningSignatureUseCase: SelectSigningSignatureUseCase = mock()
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

    @Test
    fun `text is added without any signature`() = runTest {
        val vm = loadedWithoutSignature()

        assertTrue(vm.uiState.value.canAddElement)
        vm.elements.addText("Berlin", TextStampKind.Text)

        val element = vm.uiState.value.elements.single()
        assertEquals(StampContent.Text("Berlin", TextStampKind.Text), element.content)
        assertEquals(19, element.placement.pageIndex)
        assertEquals(element.id, vm.uiState.value.selectedElementId)
        assertFalse(vm.uiState.value.hasSignature)
    }

    @Test
    fun `adding text keeps the signature underneath and selects the new element`() = runTest {
        val vm = loadedWithSignature()
        val signatureBefore = signature(vm)

        vm.elements.addText("Berlin", TextStampKind.Text)

        val elements = vm.uiState.value.elements
        assertEquals(listOf(signatureBefore.id, signatureBefore.id + 1), elements.map { it.id })
        assertEquals(signatureBefore, elements.first())
        assertEquals(StampContent.Text("Berlin", TextStampKind.Text), elements[1].content)
        assertEquals(6f, elements[1].aspectRatio)
        assertEquals(19, elements[1].placement.pageIndex)
        assertEquals(elements[1].id, vm.uiState.value.selectedElementId)
    }

    @Test
    fun `a new element goes on top`() = runTest {
        val vm = loadedWithSignature()

        vm.elements.addText("Berlin", TextStampKind.Text)
        vm.elements.addText("07.03.2026", TextStampKind.Date)

        assertEquals(listOf(1L, 2L, 3L), vm.uiState.value.elements.map { it.id })
        assertEquals(3L, vm.uiState.value.selectedElementId)
    }

    @Test
    fun `text is normalized and blank text is refused`() = runTest {
        val vm = loadedWithoutSignature()

        vm.elements.addText("   ", TextStampKind.Text)
        assertTrue(vm.uiState.value.elements.isEmpty())

        vm.elements.addText("  Ort\nDatum  ", TextStampKind.Text)
        assertEquals(StampContent.Text("Ort Datum", TextStampKind.Text), vm.uiState.value.elements.single().content)
    }

    @Test
    fun `editing keeps order, position, height and kind`() = runTest {
        val vm = loadedWithSignature()
        vm.elements.addText("07.03.2026", TextStampKind.Date)
        vm.elements.addText("Berlin", TextStampKind.Text)
        val before = vm.uiState.value.elements[1]

        vm.elements.editText(before.id, "08.03.2026 ")
        vm.elements.editText(before.id, "8 March")

        val after = vm.uiState.value.elements
        assertEquals(listOf(1L, 2L, 3L), after.map { it.id })
        assertEquals(StampContent.Text("8 March", TextStampKind.Date), after[1].content)
        assertEquals(before.placement.xPercent, after[1].placement.xPercent, 0.0001f)
        assertEquals(before.placement.yPercent, after[1].placement.yPercent, 0.0001f)
        assertEquals(heightOf(before), heightOf(after[1]), 0.0001f)
    }

    @Test
    fun `a tap on overlapping elements selects the topmost and never reorders`() = runTest {
        val vm = loadedWithSignature()
        vm.elements.addText("Berlin", TextStampKind.Text)
        vm.elements.addText("Hamburg", TextStampKind.Text)
        val first = vm.uiState.value.elements[1].placement
        vm.elements.place(3L, first)
        vm.elements.select(null)

        vm.elements.selectAt(first.xPercent + 0.01f, first.yPercent + 0.005f)

        assertEquals(3L, vm.uiState.value.selectedElementId)
        assertEquals(listOf(1L, 2L, 3L), vm.uiState.value.elements.map { it.id })

        val signature = signature(vm).placement
        vm.elements.selectAt(signature.xPercent + 0.01f, signature.yPercent + 0.01f)
        assertEquals(1L, vm.uiState.value.selectedElementId)

        vm.elements.selectAt(0.001f, 0.001f)
        assertNull(vm.uiState.value.selectedElementId)
    }

    @Test
    fun `removing the selected element clears the selection`() = runTest {
        val vm = loadedWithSignature()
        vm.elements.addText("Berlin", TextStampKind.Text)
        vm.elements.addText(TextCheck, TextStampKind.Check)

        vm.elements.remove(3L)

        assertNull(vm.uiState.value.selectedElementId)
        assertEquals(listOf(1L, 2L), vm.uiState.value.elements.map { it.id })
    }

    @Test
    fun `removing the signature lets go of its ink and keeps the other elements`() = runTest {
        val vm = loadedWithSignature()
        vm.elements.addText("Berlin", TextStampKind.Text)

        vm.elements.remove(signature(vm).id)

        val state = vm.uiState.value
        assertFalse(state.hasSignature)
        assertNull(state.signaturePreview)
        assertNull(state.signaturePath)
        assertEquals(listOf(2L), state.elements.map { it.id })
    }

    @Test
    fun `resize clamps by the element's own aspect and the readability floor`() = runTest {
        val vm = loadedWithSignature()
        vm.elements.addText(TextCheck, TextStampKind.Check)
        vm.elements.addText("A long line of text that reaches the page edge", TextStampKind.Text)

        repeat(PressesPastAnyBound) { vm.elements.resize(2L, ResizeFactor.Shrink) }
        val check = vm.uiState.value.elements[1]
        assertEquals(StampSizeBounds.Text.minHeightPercent, heightOf(check), 0.0001f)
        // Below the signature's own minimum width: the check is clamped by its aspect, not the signature's.
        assertTrue(check.placement.widthPercent < SignatureScalePolicy.MIN_WIDTH_PERCENT)

        repeat(PressesPastAnyBound) { vm.elements.resize(3L, ResizeFactor.Grow) }
        val long = vm.uiState.value.elements[2]
        assertEquals(StampSizeBounds.Text.maxWidthPercent, long.placement.widthPercent, 0.0001f)
        assertTrue(long.placement.xPercent >= SignatureScalePolicy.SAFE_MARGIN_PERCENT - 0.0001f)

        vm.elements.place(2L, check.placement.copy(widthPercent = 0f))
        assertEquals(StampSizeBounds.Text.minHeightPercent, heightOf(vm.uiState.value.elements[1]), 0.0001f)
    }

    @Test
    fun `a press at the bound writes nothing, and the reach says so`() = runTest {
        val vm = loadedWithSignature()
        vm.elements.addText(TextCheck, TextStampKind.Check)
        repeat(PressesPastAnyBound) { vm.elements.resize(2L, ResizeFactor.Shrink) }
        val atFloor = vm.uiState.value

        assertNull(SigningElementsReducer.resizeElement(atFloor, 2L, ResizeFactor.Shrink))
        val reach = SigningElementsReducer.resizeReach(atFloor.elements[1], atFloor.currentPageAspectRatio)
        assertFalse(reach.canShrink)
        assertTrue(reach.canGrow)
    }

    @Test
    fun `moving an element leaves the signature where it is`() = runTest {
        val vm = loadedWithSignature()
        vm.elements.addText("Berlin", TextStampKind.Text)
        val signature = signature(vm)
        val before = vm.uiState.value.elements[1].placement

        vm.elements.move(2L, SignatureNudgeDirection.Right)

        val after = vm.uiState.value.elements[1].placement
        assertEquals(before.xPercent + SignatureScalePolicy.MOVE_STEP_PERCENT, after.xPercent, 0.0001f)
        assertEquals(signature, signature(vm))
    }

    @Test
    fun `the signature stays on its page while paging`() = runTest {
        val vm = loadedWithSignature()
        val placed = signature(vm)

        vm.elements.onPageChanged(3)
        vm.elements.onPageAspectRatio(0.5f)

        assertEquals(3, vm.uiState.value.currentPageIndex)
        assertEquals(placed, signature(vm))
        assertTrue(vm.uiState.value.elementsOn(3).isEmpty())
        assertEquals(listOf(placed), vm.uiState.value.elementsOn(19))
    }

    @Test
    fun `a detected field on the signature's page moves only the signature`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val suggestion = SignatureFieldSuggestion(pageIndex = 19, xPercent = 0.5f, yPercent = 0.85f, widthPercent = 0.3f)
        whenever(detectSignatureFieldUseCase(7L, 20)).doSuspendableAnswer {
            gate.await()
            suggestion
        }
        val vm = loadedWithSignature()
        vm.elements.addText("Berlin", TextStampKind.Text)
        val text = vm.uiState.value.elements[1]

        gate.complete(Unit)

        assertEquals(0.5f, signature(vm).placement.xPercent, 0.0001f)
        assertEquals(19, signature(vm).placement.pageIndex)
        assertEquals(text, vm.uiState.value.elements[1])
        assertTrue(vm.uiState.value.foundSignatureField)
    }

    @Test
    fun `a detected field on another page leaves the signature and the page shown`() = runTest {
        whenever(detectSignatureFieldUseCase(7L, 20)).thenReturn(
            SignatureFieldSuggestion(pageIndex = 3, xPercent = 0.5f, yPercent = 0.85f, widthPercent = 0.3f)
        )
        val vm = loadedWithSignature()

        assertEquals(19, vm.uiState.value.currentPageIndex)
        assertEquals(19, signature(vm).placement.pageIndex)
        assertEquals(SignatureScalePolicy.defaultPlacement().xPercent, signature(vm).placement.xPercent, 0.0001f)
        assertFalse(vm.uiState.value.foundSignatureField)
    }

    @Test
    fun `add is disabled at the per-page limit`() = runTest {
        val vm = loadedWithSignature()
        repeat(StampLimits.MAX_ADDED_PER_PAGE) { vm.elements.addText("Line $it", TextStampKind.Text) }

        assertFalse(vm.uiState.value.canAddElement)
        vm.elements.addText("One more", TextStampKind.Text)
        assertEquals(StampLimits.MAX_ADDED_PER_PAGE, vm.uiState.value.elements.count { !it.isSignature })

        vm.elements.onPageChanged(3)
        assertTrue(vm.uiState.value.canAddElement)
    }

    @Test
    fun `state dumps do not contain the entered text`() = runTest {
        val vm = loadedWithSignature()
        vm.elements.addText("Berlin", TextStampKind.Text)

        assertFalse(vm.uiState.value.toString().contains("Berlin"))
    }

    @Test
    fun `a page shows only its own elements`() = runTest {
        val vm = loadedWithSignature()
        vm.elements.addText("Berlin", TextStampKind.Text)
        vm.elements.onPageChanged(3)
        vm.elements.addText(TextCheck, TextStampKind.Check)

        val state = vm.uiState.value
        assertEquals(listOf(1L, 2L), state.elementsOn(19).map { it.id })
        assertEquals(listOf(3L), state.elementsOn(3).map { it.id })
        assertTrue(state.elementsOn(5).isEmpty())
    }

    @Test
    fun `a loaded signature is selected, and nothing is once its selection is cleared`() = runTest {
        val vm = loadedWithSignature()
        assertEquals(signature(vm).id, vm.uiState.value.selectedElementId)

        vm.elements.addText("Berlin", TextStampKind.Text)
        vm.elements.remove(2L)

        assertNull(vm.uiState.value.selectedElementId)
    }

    private fun signature(vm: SignDocumentViewModel): SigningElement = checkNotNull(vm.uiState.value.signatureElement)

    private fun heightOf(element: SigningElement): Float =
        SignatureScalePolicy.heightPercent(element.placement.widthPercent, element.aspectRatio, A4_ASPECT_RATIO)

    /** Entering puts nothing on the page; the saved signature is then chosen and placed. */
    private suspend fun loadedWithSignature(): SignDocumentViewModel {
        // Built before the stubbing: the preview is a mock stubbed in its own right.
        val selected = SelectSigningSignatureResult.Selected(
            signature = SignatureItem("files/default.png", 1L),
            preview = signaturePreview(),
            isTransient = false
        )
        whenever(selectSigningSignatureUseCase(SelectSigningSignatureRequest.Saved)).thenReturn(selected)
        return loadedWithoutSignature().also { it.useSavedSignature() }
    }

    private suspend fun loadedWithoutSignature(): SignDocumentViewModel {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        return viewModel().also { it.load(7L, SessionKey) }
    }

    private fun viewModel() =
        SignDocumentViewModel(
            loadSigningSessionUseCase = loadSigningSessionUseCase,
            detectSignatureFieldUseCase = detectSignatureFieldUseCase,
            selectSigningSignatureUseCase = selectSigningSignatureUseCase,
            saveDocumentRevisionUseCase = mock<SaveDocumentRevisionUseCase>(),
            savedSignatureRepository = mock<SavedSignatureRepository>(),
            stringResourceProvider = stringResourceProvider,
            // One unit of width per character: easy aspects to reason about.
            textStampImages = TextStampImageUseCase(measurer = { text -> text.length.toFloat() }, previewRenderer = { ByteArray(0) }),
            clock = SystemDefaultZoneClock
        )

    private fun loadSuccess() = LoadSigningSessionResult.Success(
        document = document,
        revision = EditableRevision(0L, emptyList(), null, PageLayout.identity(20)),
        signaturePreview = null,
        hasSavedSignature = true,
        unavailableReason = null,
        pageCount = 20,
        currentPageIndex = 19
    )

    private fun signaturePreview(): Bitmap = mock<Bitmap>().also {
        whenever(it.width).thenReturn(400)
        whenever(it.height).thenReturn(100)
    }

    private companion object {
        const val A4_ASPECT_RATIO = 0.7071f
        const val SessionKey = "session-1"
        const val TextCheck = "✓"

        // More − or + presses than any element needs to go from one bound to the other.
        const val PressesPastAnyBound = 60
    }
}
