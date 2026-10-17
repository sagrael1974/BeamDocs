package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signatures.usecase.DetectSignatureFieldUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionResult
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyResult
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureRequest
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureResult
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.TextStampImageUseCase
import kotlinx.coroutines.Dispatchers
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
    private val saveSignedCopyUseCase: SaveSignedCopyUseCase = mock()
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

    private fun viewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()) =
        SignDocumentViewModel(
            loadSigningSessionUseCase = loadSigningSessionUseCase,
            detectSignatureFieldUseCase = detectSignatureFieldUseCase,
            selectSigningSignatureUseCase = selectSigningSignatureUseCase,
            saveSignedCopyUseCase = saveSignedCopyUseCase,
            savedSignatureRepository = savedSignatureRepository,
            stringResourceProvider = stringResourceProvider,
            textStampImages = TextStampImageUseCase(measurer = { text -> text.length.toFloat() }, previewRenderer = { ByteArray(0) }),
            savedStateHandle = savedStateHandle
        )

    private fun loadSuccess(currentPageIndex: Int = 19) = LoadSigningSessionResult.Success(
        document = document,
        signaturePreview = null,
        signaturePath = null,
        hasSavedSignature = false,
        unavailableReason = null,
        pageCount = 20,
        currentPageIndex = currentPageIndex,
        placement = SignaturePlacement(
            pageIndex = currentPageIndex,
            xPercent = 0.32f,
            yPercent = 0.72f,
            widthPercent = 0.36f
        ),
        foundSignatureField = false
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
    fun `changing pages preserves each page's placement`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)

        // Place on the default (last) page 19.
        vm.updatePlacement(vm.uiState.value.currentPlacement.copy(xPercent = 0.5f))
        assertEquals(19, vm.uiState.value.placementByPage[19]!!.pageIndex)
        assertEquals(0.5f, vm.uiState.value.placementByPage[19]!!.xPercent)

        // Move to page 5 and place there.
        vm.onPageChanged(5)
        assertEquals(5, vm.uiState.value.currentPageIndex)
        vm.updatePlacement(vm.uiState.value.currentPlacement.copy(xPercent = 0.1f))
        assertEquals(5, vm.uiState.value.placementByPage[5]!!.pageIndex)
        assertEquals(0.1f, vm.uiState.value.currentPlacement.xPercent)

        // The page 19 placement is untouched.
        assertEquals(0.5f, vm.uiState.value.placementByPage[19]!!.xPercent)

        // And returning to page 19 restores its placement as the current one.
        vm.onPageChanged(19)
        assertEquals(0.5f, vm.uiState.value.currentPlacement.xPercent)
        assertEquals(19, vm.uiState.value.currentPlacement.pageIndex)
    }

    @Test
    fun `placement update clamps signature width to allowed gesture range`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)

        vm.updatePlacement(vm.uiState.value.currentPlacement.copy(widthPercent = 0.9f))

        assertEquals(0.62f, vm.uiState.value.currentPlacement.widthPercent, 0.0001f)
    }

    @Test
    fun `restores page and placement from SavedStateHandle`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val restored = hashMapOf(
            7 to SignaturePlacement(pageIndex = 7, xPercent = 0.2f, yPercent = 0.5f, widthPercent = 0.3f)
        )
        val vm = viewModel(
            SavedStateHandle(
                mapOf(
                    "sign_current_page_index" to 7,
                    "sign_placement_by_page" to restored
                )
            )
        )

        vm.load(7L, SessionKey)

        assertEquals(7, vm.uiState.value.currentPageIndex)
        assertEquals(0.2f, vm.uiState.value.currentPlacement.xPercent)
        assertEquals(7, vm.uiState.value.currentPlacement.pageIndex)
    }

    @Test
    fun `page and placement survive a ViewModel recreated after process death`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val handle = SavedStateHandle()
        val first = viewModel(handle)
        first.load(7L, SessionKey)
        first.onPageChanged(5)
        first.updatePlacement(first.uiState.value.currentPlacement.copy(xPercent = 0.1f))

        val recreated = viewModel(handle)
        recreated.load(7L, SessionKey)

        assertEquals(5, recreated.uiState.value.currentPageIndex)
        assertEquals(0.1f, recreated.uiState.value.currentPlacement.xPercent)
        assertTrue(recreated.uiState.value.userMovedSignature)
    }

    @Test
    fun `save signs the currently visible page`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(selectSigningSignatureUseCase(SelectSigningSignatureRequest.Saved))
            .thenReturn(
                SelectSigningSignatureResult.Selected(
                    signature = SignatureItem("files/default.png", 1L),
                    preview = mock<Bitmap>(),
                    isTransient = false
                )
            )
        whenever(saveSignedCopyUseCase(any(), any())).thenReturn(SaveSignedCopyResult.Success(null))

        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature()
        vm.onPageChanged(12)
        vm.updatePlacement(vm.uiState.value.currentPlacement)

        vm.saveSignedCopy()

        vm.saveSignedCopy()
        verify(saveSignedCopyUseCase, times(1)).invoke(
            eq(7L),
            check { stamps ->
                val signature = stamps.single()
                assertEquals(StampContent.Signature("files/default.png"), signature.content)
                assertEquals(12, signature.placement.pageIndex)
            }
        )
        assertTrue(vm.uiState.value.saveCompleted)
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
        whenever(saveSignedCopyUseCase(any(), any())).thenReturn(SaveSignedCopyResult.Success(null))

        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature()
        vm.addTextElement("Jan Kowalski", TextStampKind.Text)
        vm.addTextElement("17.10.2026", TextStampKind.Date)
        vm.addTextElement(TextStampSpec.CHECK_MARK, TextStampKind.Check)

        vm.saveSignedCopy()

        verify(saveSignedCopyUseCase).invoke(
            eq(7L),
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
        whenever(saveSignedCopyUseCase(any(), any())).thenReturn(SaveSignedCopyResult.Success(document))
        whenever(savedSignatureRepository.promoteToDefault(any()))
            .thenReturn(SignatureItem("files/default.png", 2L))

        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.saveSignatureFromImage(mock<OperationalUri>())
        // A one-off is active, so the placement-phase checkbox is offered.
        assertTrue(vm.uiState.value.canPromoteSignature)

        // Opt in during placement, then save.
        vm.setPromoteSignatureOnSave(true)
        vm.saveSignedCopy()

        // The terminal event carries only the new copy; promotion already happened.
        val ready = vm.events.first() as SignDocumentEvent.SignedCopyReady
        assertEquals(document.id, ready.document.id)

        verify(savedSignatureRepository).promoteToDefault(SignatureItem("cache/transient.png", 1L))
        assertTrue(vm.uiState.value.hasSavedSignature)
        assertFalse(vm.uiState.value.signatureIsTransient)
        assertEquals("files/default.png", vm.uiState.value.signaturePath)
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
        whenever(saveSignedCopyUseCase(any(), any())).thenReturn(SaveSignedCopyResult.Success(document))

        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.saveSignatureFromImage(mock<OperationalUri>())
        vm.saveSignedCopy()

        vm.events.first() as SignDocumentEvent.SignedCopyReady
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

        // Rotation recreates the activity; the session composes again with its saved key.
        vm.load(7L, SessionKey)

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

        assertNull(vm.uiState.value.signaturePreview)
        assertFalse(vm.uiState.value.signatureIsTransient)
        verify(savedSignatureRepository, times(2)).clearTransient()
    }

    @Test
    fun `applies detected field automatically when the user has not moved`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(detectSignatureFieldUseCase(any(), any())).thenReturn(
            SignatureFieldSuggestion(xPercent = 0.4f, yPercent = 0.8f, widthPercent = 0.3f, pageIndex = 3)
        )
        val vm = viewModel()

        vm.load(7L, SessionKey)

        assertEquals(3, vm.uiState.value.currentPageIndex)
        assertEquals(0.4f, vm.uiState.value.currentPlacement.xPercent)
        assertTrue(vm.uiState.value.foundSignatureField)
    }

    @Test
    fun `does not steal control when the user already moved`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(detectSignatureFieldUseCase(any(), any())).thenReturn(
            SignatureFieldSuggestion(xPercent = 0.4f, yPercent = 0.8f, widthPercent = 0.3f, pageIndex = 3)
        )
        val vm = viewModel(
            SavedStateHandle(
                mapOf(
                    "sign_current_page_index" to 19,
                    "sign_user_moved" to true
                )
            )
        )

        vm.load(7L, SessionKey)

        // Stayed on the user's page; the detected field is not applied.
        assertEquals(19, vm.uiState.value.currentPageIndex)
        assertFalse(vm.uiState.value.foundSignatureField)
        assertFalse(3 in vm.uiState.value.placementByPage)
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
        vm.updatePlacement(vm.uiState.value.currentPlacement.copy(xPercent = 0.4f, yPercent = 0.5f))

        vm.moveSignature(SignatureNudgeDirection.Right)

        assertEquals(0.4f + SignatureScalePolicy.MOVE_STEP_PERCENT, vm.uiState.value.currentPlacement.xPercent, 0.0001f)
        assertEquals(0.5f, vm.uiState.value.currentPlacement.yPercent, 0.0001f)
    }

    @Test
    fun `move signature is a no-op without a signature preview`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        val before = vm.uiState.value.currentPlacement

        vm.moveSignature(SignatureNudgeDirection.Up)

        assertEquals(before, vm.uiState.value.currentPlacement)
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
        vm.updatePlacement(vm.uiState.value.currentPlacement.copy(widthPercent = 0.3f))

        vm.resizeSignature(SignatureScalePolicy.RESIZE_STEP_PERCENT)
        assertEquals(0.3f + SignatureScalePolicy.RESIZE_STEP_PERCENT, vm.uiState.value.currentPlacement.widthPercent, 0.0001f)

        // Shrinking past the minimum clamps to the policy floor.
        vm.resizeSignature(-1f)
        assertEquals(SignatureScalePolicy.MIN_WIDTH_PERCENT, vm.uiState.value.currentPlacement.widthPercent, 0.0001f)
    }

    @Test
    fun `default size is driven by height once the signature is known`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        // The seeded placement is width-based: nothing knows the aspect ratios yet.
        assertEquals(0.36f, vm.uiState.value.currentPlacement.widthPercent, 0.0001f)

        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))

        // 4:1 ink on the assumed A4 page: 5,5% of the page height.
        assertEquals(0.3111f, vm.uiState.value.currentPlacement.widthPercent, 0.0001f)

        // A page with a different aspect ratio re-sizes it to the same target height.
        vm.onPageAspectRatio(0.5f)
        assertEquals(0.44f, vm.uiState.value.currentPlacement.widthPercent, 0.0001f)
    }

    @Test
    fun `tall ink no longer takes half the page`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)

        // The QA scribble: aspect 0,52 covered 49,8% of the page height at width 0,36.
        vm.useSavedSignature(preview = signaturePreview(width = 52, height = 100))

        val placement = vm.uiState.value.currentPlacement
        val heightPercent = placement.widthPercent * A4_ASPECT_RATIO / 0.52f
        assertEquals(SignatureScalePolicy.MIN_WIDTH_PERCENT, placement.widthPercent, 0.0001f)
        assertTrue(heightPercent < SignatureScalePolicy.MAX_HEIGHT_PERCENT)
    }

    @Test
    fun `a placement the user positioned is never re-sized by the default`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)

        vm.updatePlacement(vm.uiState.value.currentPlacement.copy(widthPercent = 0.5f))
        assertTrue(vm.uiState.value.currentPlacement.isUserPositioned)

        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))
        vm.onPageAspectRatio(0.5f)

        assertEquals(0.5f, vm.uiState.value.currentPlacement.widthPercent, 0.0001f)
    }

    @Test
    fun `placement keeps a safe margin from the page edge`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L, SessionKey)
        vm.useSavedSignature(preview = signaturePreview(width = 400, height = 100))

        // The overlay clamps in pixel space and can hand back a flush-to-edge placement.
        vm.updatePlacement(vm.uiState.value.currentPlacement.copy(xPercent = 0f, yPercent = 0f))

        assertEquals(
            SignatureScalePolicy.SAFE_MARGIN_PERCENT,
            vm.uiState.value.currentPlacement.xPercent,
            0.0001f
        )
        assertEquals(
            SignatureScalePolicy.SAFE_MARGIN_PERCENT,
            vm.uiState.value.currentPlacement.yPercent,
            0.0001f
        )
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
    }
}
