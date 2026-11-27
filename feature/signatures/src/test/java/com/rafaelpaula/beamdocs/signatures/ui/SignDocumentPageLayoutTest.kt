package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.repository.DocumentRevisionRepository
import com.rafaelpaula.beamdocs.signatures.usecase.DetectSignatureFieldUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionResult
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveDocumentRevisionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureRequest
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureResult
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.TextStampImageUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * Page tools R3b (K2): the editor shows a revision with a committed layout on its display pages and
 * saves its elements on their source pages, through the one mapping in `SigningRevisionMapping`.
 * Layout 3-1-2: display page 1 shows source page 3, display 2 source 1, display 3 source 2.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SignDocumentPageLayoutTest {
    private val loadSigningSessionUseCase: LoadSigningSessionUseCase = mock()
    private val detectSignatureFieldUseCase: DetectSignatureFieldUseCase = mock()
    private val selectSigningSignatureUseCase: SelectSigningSignatureUseCase = mock()
    private val stringResourceProvider: StringResourceProvider = mock()
    private val revisions = RecordingRevisions()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        whenever(stringResourceProvider.getString(any())).thenReturn("")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** AC1 and AC7. */
    @Test
    fun `a saved signature on source page 2 opens on display page 3 and opening is no change`() = runTest {
        val vm = opened(EditableRevision(4L, listOf(signatureOnSource(1)), PNG, LAYOUT))

        val state = vm.uiState.value
        val signature = checkNotNull(state.signatureElement)
        assertEquals("display page 3", 2, signature.placement.pageIndex)
        assertEquals("TalkBack reads page 3", 3, signature.spokenPageNumber)
        assertFalse("opening alone is no change", state.hasChanges)
        assertFalse(state.canSave)
    }

    /** AC2 and AC6. */
    @Test
    fun `an element added on display page 3 saves on source page 2 with the loaded layout`() = runTest {
        val vm = opened(EditableRevision(4L, listOf(signatureOnSource(1), textOnSource(0)), PNG, LAYOUT), page = 2)

        vm.elements.addText("Synthetic", TextStampKind.Text)
        vm.save()

        val (layout, elements) = revisions.saves.single()
        assertSame("the loaded layout reaches the save unchanged", LAYOUT, layout)
        assertEquals("existing elements keep their source page, the new one maps", listOf(1, 0, 1), elements.map { it.placement.pageIndex })
        assertTrue(vm.uiState.value.saveCompleted)
    }

    @Test
    fun `a field suggested on display page 3 saves on source page 2`() = runTest {
        whenever(detectSignatureFieldUseCase(any(), any())).thenReturn(
            SignatureFieldSuggestion(xPercent = 0.4f, yPercent = 0.8f, widthPercent = 0.3f, pageIndex = 2)
        )
        val vm = opened(EditableRevision(0L, emptyList(), null, LAYOUT), page = 2)
        val selected = SelectSigningSignatureResult.Selected(SignatureItem("files/default.png", 1L), ink(), isTransient = false)
        whenever(selectSigningSignatureUseCase(SelectSigningSignatureRequest.Saved)).thenReturn(selected)

        vm.useSavedSignature()
        assertTrue(vm.uiState.value.foundSignatureField)
        vm.save()

        val saved = revisions.saves.single().second.single()
        assertEquals(1, saved.placement.pageIndex)
        assertEquals(0.4f, saved.placement.xPercent, 0.0001f)
        assertEquals(0.8f, saved.placement.yPercent, 0.0001f)
    }

    @Test
    fun `per-page limits count display pages`() = runTest {
        val full = (1L..StampLimits.MAX_ADDED_PER_PAGE).map { textOnSource(1, id = it) }
        val vm = opened(EditableRevision(4L, full, null, LAYOUT), page = 2)

        assertFalse("display page 3 holds source page 2's elements", vm.uiState.value.canAddElement)
        assertTrue("display page 2 is source page 1", vm.uiState.value.copy(currentPageIndex = 1).canAddElement)
    }

    @Test
    fun `a refused and a cancelled save map the same elements again, never twice`() = runTest {
        revisions.outcomes += { RevisionSaveOutcome.Stale }
        revisions.outcomes += { awaitCancellation() }
        val vm = opened(EditableRevision(4L, listOf(signatureOnSource(1)), PNG, LAYOUT), page = 2)
        vm.elements.addText("Synthetic", TextStampKind.Text)

        vm.save()
        vm.save()
        vm.cancelSave()
        vm.save()

        assertEquals(3, revisions.saves.size)
        val first = revisions.saves.first().second
        revisions.saves.forEach { (layout, elements) ->
            assertSame(LAYOUT, layout)
            assertEquals(first, elements)
        }
        assertEquals(listOf(1, 1), first.map { it.placement.pageIndex })
        assertEquals("the session still shows display pages", listOf(2, 2), vm.uiState.value.elements.map { it.placement.pageIndex })
    }

    private suspend fun opened(revision: EditableRevision, page: Int = 0): SignDocumentViewModel {
        val signatureInk = ink().takeIf { revision.signaturePng != null }
        whenever(loadSigningSessionUseCase(DOCUMENT.id)).thenReturn(
            LoadSigningSessionResult.Success(
                document = DOCUMENT,
                revision = revision,
                signaturePreview = signatureInk,
                hasSavedSignature = true,
                unavailableReason = null,
                pageCount = PAGES,
                currentPageIndex = PAGES - 1
            )
        )
        return SignDocumentViewModel(
            loadSigningSessionUseCase = loadSigningSessionUseCase,
            detectSignatureFieldUseCase = detectSignatureFieldUseCase,
            selectSigningSignatureUseCase = selectSigningSignatureUseCase,
            saveDocumentRevisionUseCase = SaveDocumentRevisionUseCase(revisions),
            savedSignatureRepository = mock<SavedSignatureRepository>(),
            stringResourceProvider = stringResourceProvider,
            textStampImages = TextStampImageUseCase(measurer = { text -> text.length.toFloat() }, previewRenderer = { ByteArray(0) }),
            clock = SystemDefaultZoneClock
        ).also { it.load(DOCUMENT.id, "session", initialPageIndex = page) }
    }

    private fun ink(): Bitmap = mock<Bitmap>().also {
        whenever(it.width).thenReturn(400)
        whenever(it.height).thenReturn(100)
    }

    private fun signatureOnSource(page: Int) =
        RevisionElement(1L, StampContent.Signature(COMMITTED_REF), SignaturePlacement(page, 0.1f, 0.7f, 0.2f), 4f)

    private fun textOnSource(page: Int, id: Long = 2L) =
        RevisionElement(id, StampContent.Text("Kept", TextStampKind.Text), SignaturePlacement(page, 0.2f, 0.2f, 0.2f), 4f)

    /** Records every save; answers with the queued outcomes, then with success. */
    private class RecordingRevisions : DocumentRevisionRepository {
        val saves = mutableListOf<Pair<PageLayout, List<RevisionElement>>>()
        val outcomes = ArrayDeque<suspend () -> RevisionSaveOutcome>()

        override suspend fun loadRevision(documentId: Long): RevisionLoadOutcome = throw UnsupportedOperationException()

        override suspend fun saveRevision(
            documentId: Long,
            expectedRevision: Long,
            layout: PageLayout,
            elements: List<RevisionElement>
        ): RevisionSaveOutcome {
            saves += layout to elements
            return outcomes.removeFirstOrNull()?.invoke() ?: RevisionSaveOutcome.Saved(expectedRevision + 1, null)
        }
    }

    private companion object {
        const val PAGES = 3
        const val COMMITTED_REF = "artifact:document_thumbnail:committed"
        val PNG = byteArrayOf(1)
        val LAYOUT: PageLayout = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 0, 0)))
        val DOCUMENT = DocumentItem(id = 7L, fileName = "Synthetic.pdf", fileUri = "", thumbnailUri = null, createdAt = 1L, pageCount = PAGES)
    }
}
