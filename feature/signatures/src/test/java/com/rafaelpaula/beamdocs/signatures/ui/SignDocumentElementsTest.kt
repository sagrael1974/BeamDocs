package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signatures.policy.StampSizeBounds
import com.rafaelpaula.beamdocs.signatures.usecase.DetectSignatureFieldUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionResult
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyUseCase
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

/** Fill and Sign Lite Slice 3B: several elements in the signing state, through the ViewModel. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SignDocumentElementsTest {
    private val loadSigningSessionUseCase: LoadSigningSessionUseCase = mock()
    private val detectSignatureFieldUseCase: DetectSignatureFieldUseCase = mock()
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
    fun `adding text keeps the signature underneath and selects the new element`() = runTest {
        val vm = loadedWithSignature()
        val signatureBefore = vm.uiState.value.currentPlacement

        vm.addTextElement("Berlin", TextStampKind.Text)

        val elements = vm.uiState.value.elements
        assertEquals(listOf(SigningElement.SIGNATURE_ID, 1L), elements.map { it.id })
        assertEquals(signatureBefore, elements.first().placement)
        assertEquals(StampContent.Text("Berlin", TextStampKind.Text), elements[1].content)
        assertEquals(6f, elements[1].aspectRatio)
        assertEquals(19, elements[1].placement.pageIndex)
        assertEquals(1L, vm.uiState.value.selectedElementId)
    }

    @Test
    fun `a new element goes on top`() = runTest {
        val vm = loadedWithSignature()

        vm.addTextElement("Berlin", TextStampKind.Text)
        vm.addTextElement("07.03.2026", TextStampKind.Date)

        assertEquals(listOf(0L, 1L, 2L), vm.uiState.value.elements.map { it.id })
        assertEquals(2L, vm.uiState.value.selectedElementId)
    }

    @Test
    fun `text is normalized and blank text is refused`() = runTest {
        val vm = loadedWithSignature()

        vm.addTextElement("   ", TextStampKind.Text)
        assertTrue(vm.uiState.value.addedElements.isEmpty())

        vm.addTextElement("  Ort\nDatum  ", TextStampKind.Text)
        assertEquals(StampContent.Text("Ort Datum", TextStampKind.Text), vm.uiState.value.addedElements.single().content)
    }

    @Test
    fun `nothing can be added before a signature is placed`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess(signaturePreview = null))
        val vm = viewModel()
        vm.load(7L, SessionKey)

        assertFalse(vm.uiState.value.canAddElement)
        vm.addTextElement("Berlin", TextStampKind.Text)

        assertTrue(vm.uiState.value.elements.isEmpty())
    }

    @Test
    fun `editing keeps order, position, height and kind`() = runTest {
        val vm = loadedWithSignature()
        vm.addTextElement("07.03.2026", TextStampKind.Date)
        vm.addTextElement("Berlin", TextStampKind.Text)
        val before = vm.uiState.value.addedElements.first()

        vm.editTextElement(1L, "08.03.2026 ")
        vm.editTextElement(1L, "8 March")

        val after = vm.uiState.value.addedElements
        assertEquals(listOf(1L, 2L), after.map { it.id })
        assertEquals(StampContent.Text("8 March", TextStampKind.Date), after.first().content)
        assertEquals(before.placement.xPercent, after.first().placement.xPercent, 0.0001f)
        assertEquals(before.placement.yPercent, after.first().placement.yPercent, 0.0001f)
        assertEquals(heightOf(before), heightOf(after.first()), 0.0001f)
    }

    @Test
    fun `a tap on overlapping elements selects the topmost and never reorders`() = runTest {
        val vm = loadedWithSignature()
        vm.addTextElement("Berlin", TextStampKind.Text)
        vm.addTextElement("Hamburg", TextStampKind.Text)
        val first = vm.uiState.value.addedElements.first().placement
        vm.placeElement(2L, first)
        vm.selectElement(null)

        vm.selectElementAt(first.xPercent + 0.01f, first.yPercent + 0.005f)

        assertEquals(2L, vm.uiState.value.selectedElementId)
        assertEquals(listOf(0L, 1L, 2L), vm.uiState.value.elements.map { it.id })

        val signature = vm.uiState.value.currentPlacement
        vm.selectElementAt(signature.xPercent + 0.01f, signature.yPercent + 0.01f)
        assertEquals(SigningElement.SIGNATURE_ID, vm.uiState.value.selectedElementId)

        vm.selectElementAt(0.001f, 0.001f)
        assertNull(vm.uiState.value.selectedElementId)
    }

    @Test
    fun `removing the selected element clears the selection, the signature stays`() = runTest {
        val vm = loadedWithSignature()
        vm.addTextElement("Berlin", TextStampKind.Text)
        vm.addTextElement(TextCheck, TextStampKind.Check)

        vm.removeElement(2L)
        vm.removeElement(SigningElement.SIGNATURE_ID)

        assertNull(vm.uiState.value.selectedElementId)
        assertEquals(listOf(0L, 1L), vm.uiState.value.elements.map { it.id })
    }

    @Test
    fun `resize clamps by the element's own aspect and the readability floor`() = runTest {
        val vm = loadedWithSignature()
        vm.addTextElement(TextCheck, TextStampKind.Check)
        vm.addTextElement("A long line of text that reaches the page edge", TextStampKind.Text)

        vm.resizeElement(1L, -1f)
        val check = vm.uiState.value.addedElements[0]
        assertEquals(StampSizeBounds.Text.minHeightPercent, heightOf(check), 0.0001f)
        // Below the signature's own minimum width: the check is clamped by its aspect, not the signature's.
        assertTrue(check.placement.widthPercent < SignatureScalePolicy.MIN_WIDTH_PERCENT)

        vm.resizeElement(2L, 1f)
        val long = vm.uiState.value.addedElements[1]
        assertEquals(StampSizeBounds.Text.maxWidthPercent, long.placement.widthPercent, 0.0001f)
        assertTrue(long.placement.xPercent >= SignatureScalePolicy.SAFE_MARGIN_PERCENT - 0.0001f)

        vm.placeElement(1L, check.placement.copy(widthPercent = 0f))
        assertEquals(StampSizeBounds.Text.minHeightPercent, heightOf(vm.uiState.value.addedElements[0]), 0.0001f)
    }

    @Test
    fun `moving an element leaves the signature where it is`() = runTest {
        val vm = loadedWithSignature()
        vm.addTextElement("Berlin", TextStampKind.Text)
        val signature = vm.uiState.value.currentPlacement
        val before = vm.uiState.value.addedElements.single().placement

        vm.moveElement(1L, com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection.Right)

        val after = vm.uiState.value.addedElements.single().placement
        assertEquals(before.xPercent + SignatureScalePolicy.MOVE_STEP_PERCENT, after.xPercent, 0.0001f)
        assertEquals(signature, vm.uiState.value.currentPlacement)
    }

    @Test
    fun `a detected field still moves only the signature`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val suggestion = SignatureFieldSuggestion(pageIndex = 19, xPercent = 0.5f, yPercent = 0.85f, widthPercent = 0.3f)
        whenever(detectSignatureFieldUseCase(7L, 20)).doSuspendableAnswer {
            gate.await()
            suggestion
        }
        val vm = loadedWithSignature()
        vm.addTextElement("Berlin", TextStampKind.Text)
        val text = vm.uiState.value.addedElements.single()

        gate.complete(Unit)

        assertEquals(0.5f, vm.uiState.value.currentPlacement.xPercent, 0.0001f)
        assertEquals(text, vm.uiState.value.addedElements.single())
    }

    @Test
    fun `add is disabled at the per-page limit`() = runTest {
        val vm = loadedWithSignature()
        repeat(StampLimits.MAX_ADDED_PER_PAGE) { vm.addTextElement("Line $it", TextStampKind.Text) }

        assertFalse(vm.uiState.value.canAddElement)
        vm.addTextElement("One more", TextStampKind.Text)
        assertEquals(StampLimits.MAX_ADDED_PER_PAGE, vm.uiState.value.addedElements.size)

        vm.onPageChanged(3)
        assertTrue(vm.uiState.value.canAddElement)
    }

    @Test
    fun `process death drops text elements and keeps the signature placement`() = runTest {
        val handle = SavedStateHandle()
        val first = loadedWithSignature(handle)
        first.updatePlacement(first.uiState.value.currentPlacement.copy(xPercent = 0.2f))
        first.addTextElement("Berlin", TextStampKind.Text)
        val signature = first.uiState.value.currentPlacement

        // The one-off signature does not survive either; the recreated session loads without it.
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess(signaturePreview = null))
        val recreated = viewModel(handle)
        recreated.load(7L, SessionKey)

        assertTrue(recreated.uiState.value.addedElements.isEmpty())
        assertNull(recreated.uiState.value.selectedElementId)
        assertEquals(signature, recreated.uiState.value.currentPlacement)
        assertFalse(handle.keys().any { key -> handle.get<Any>(key).toString().contains("Berlin") })
    }

    @Test
    fun `state dumps do not contain the entered text`() = runTest {
        val vm = loadedWithSignature()
        vm.addTextElement("Berlin", TextStampKind.Text)

        assertFalse(vm.uiState.value.toString().contains("Berlin"))
    }

    private fun heightOf(element: SigningElement): Float =
        SignatureScalePolicy.heightPercent(element.placement.widthPercent, element.aspectRatio, A4_ASPECT_RATIO)

    private suspend fun loadedWithSignature(handle: SavedStateHandle = SavedStateHandle()): SignDocumentViewModel {
        val success = loadSuccess(signaturePreview = signaturePreview())
        whenever(loadSigningSessionUseCase(7L)).thenReturn(success)
        return viewModel(handle).also { it.load(7L, SessionKey) }
    }

    private fun viewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()) =
        SignDocumentViewModel(
            loadSigningSessionUseCase = loadSigningSessionUseCase,
            detectSignatureFieldUseCase = detectSignatureFieldUseCase,
            selectSigningSignatureUseCase = mock<SelectSigningSignatureUseCase>(),
            saveSignedCopyUseCase = mock<SaveSignedCopyUseCase>(),
            savedSignatureRepository = mock<SavedSignatureRepository>(),
            stringResourceProvider = stringResourceProvider,
            // One unit of width per character: easy aspects to reason about.
            textStampImages = TextStampImageUseCase(measurer = { text -> text.length.toFloat() }, previewRenderer = { ByteArray(0) }),
            savedStateHandle = savedStateHandle
        )

    private fun loadSuccess(signaturePreview: Bitmap?) = LoadSigningSessionResult.Success(
        document = document,
        signaturePreview = signaturePreview,
        signaturePath = signaturePreview?.let { "files/default.png" },
        hasSavedSignature = signaturePreview != null,
        unavailableReason = null,
        pageCount = 20,
        currentPageIndex = 19,
        placement = SignaturePlacement(pageIndex = 19, xPercent = 0.32f, yPercent = 0.72f, widthPercent = 0.36f),
        foundSignatureField = false
    )

    private fun signaturePreview(): Bitmap = mock<Bitmap>().also {
        whenever(it.width).thenReturn(400)
        whenever(it.height).thenReturn(100)
    }

    private companion object {
        const val A4_ASPECT_RATIO = 0.7071f
        const val SessionKey = "session-1"
        const val TextCheck = "✓"
    }

    @Test
    fun `a page shows the signature where it sits there and only its own elements`() = runTest {
        val vm = loadedWithSignature()
        vm.addTextElement("Berlin", TextStampKind.Text)
        vm.onPageChanged(3)
        vm.addTextElement(TextCheck, TextStampKind.Check)

        val state = vm.uiState.value
        assertEquals(listOf(SigningElement.SIGNATURE_ID, 1L), state.elementsOn(19).map { it.id })
        assertEquals(state.placementFor(19), state.elementsOn(19).first().placement)
        assertEquals(listOf(SigningElement.SIGNATURE_ID, 2L), state.elementsOn(3).map { it.id })
        assertEquals(listOf(SigningElement.SIGNATURE_ID), state.elementsOn(5).map { it.id })
    }

    @Test
    fun `with nothing selected the signature is the one with the handle`() = runTest {
        val vm = loadedWithSignature()
        assertEquals(SigningElement.SIGNATURE_ID, vm.uiState.value.selectedId)

        vm.addTextElement("Berlin", TextStampKind.Text)
        assertEquals(1L, vm.uiState.value.selectedId)

        vm.removeElement(1L)
        assertEquals(SigningElement.SIGNATURE_ID, vm.uiState.value.selectedId)
    }
}
