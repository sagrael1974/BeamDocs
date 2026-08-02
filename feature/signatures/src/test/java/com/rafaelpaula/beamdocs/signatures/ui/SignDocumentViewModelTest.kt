package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.usecase.DetectSignatureFieldUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionResult
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.RenderSigningPageUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyResult
import com.rafaelpaula.beamdocs.signatures.usecase.SaveSignedCopyUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureRequest
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureResult
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.check
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SignDocumentViewModelTest {
    private val loadSigningSessionUseCase: LoadSigningSessionUseCase = mock()
    private val renderSigningPageUseCase: RenderSigningPageUseCase = mock()
    private val detectSignatureFieldUseCase: DetectSignatureFieldUseCase = mock()
    private val selectSigningSignatureUseCase: SelectSigningSignatureUseCase = mock()
    private val saveSignedCopyUseCase: SaveSignedCopyUseCase = mock()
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
            renderSigningPageUseCase = renderSigningPageUseCase,
            detectSignatureFieldUseCase = detectSignatureFieldUseCase,
            selectSigningSignatureUseCase = selectSigningSignatureUseCase,
            saveSignedCopyUseCase = saveSignedCopyUseCase,
            stringResourceProvider = stringResourceProvider,
            savedStateHandle = savedStateHandle
        )

    private fun loadSuccess(currentPageIndex: Int = 19) = LoadSigningSessionResult.Success(
        document = document,
        signaturePreview = null,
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

        vm.load(7L)

        assertEquals(19, vm.uiState.value.currentPageIndex)
        assertEquals(20, vm.uiState.value.pageCount)
    }

    @Test
    fun `changing pages preserves each page's placement`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        val vm = viewModel()
        vm.load(7L)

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

        vm.load(7L)

        assertEquals(7, vm.uiState.value.currentPageIndex)
        assertEquals(0.2f, vm.uiState.value.currentPlacement.xPercent)
        assertEquals(7, vm.uiState.value.currentPlacement.pageIndex)
    }

    @Test
    fun `save signs the currently visible page`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(selectSigningSignatureUseCase(SelectSigningSignatureRequest.Saved))
            .thenReturn(SelectSigningSignatureResult.Selected(mock<Bitmap>()))
        whenever(saveSignedCopyUseCase(any(), any())).thenReturn(SaveSignedCopyResult.Success(null))

        val vm = viewModel()
        vm.load(7L)
        vm.useSavedSignature()
        vm.onPageChanged(12)
        vm.updatePlacement(vm.uiState.value.currentPlacement)

        vm.saveSignedCopy()

        verify(saveSignedCopyUseCase).invoke(
            eq(7L),
            check { placement -> assertEquals(12, placement.pageIndex) }
        )
    }

    @Test
    fun `applies detected field automatically when the user has not moved`() = runTest {
        whenever(loadSigningSessionUseCase(7L)).thenReturn(loadSuccess())
        whenever(detectSignatureFieldUseCase(any(), any())).thenReturn(
            SignatureFieldSuggestion(xPercent = 0.4f, yPercent = 0.8f, widthPercent = 0.3f, pageIndex = 3)
        )
        val vm = viewModel()

        vm.load(7L)

        assertEquals(3, vm.uiState.value.currentPageIndex)
        assertEquals(0.4f, vm.uiState.value.currentPlacement.xPercent)
        assertTrue(vm.uiState.value.foundSignatureField)
        assertNull(vm.uiState.value.pendingFieldSuggestion)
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

        vm.load(7L)

        // Stayed on the user's page; the field is offered, not applied.
        assertEquals(19, vm.uiState.value.currentPageIndex)
        assertNotNull(vm.uiState.value.pendingFieldSuggestion)
        assertEquals(3, vm.uiState.value.pendingFieldSuggestion!!.pageIndex)

        // Opting in applies it.
        vm.goToFoundField()
        assertEquals(3, vm.uiState.value.currentPageIndex)
        assertNull(vm.uiState.value.pendingFieldSuggestion)
    }
}
