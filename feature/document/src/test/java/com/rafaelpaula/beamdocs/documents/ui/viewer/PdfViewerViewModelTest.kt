package com.rafaelpaula.beamdocs.documents.ui.viewer

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.file.PdfPageOpenResult
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderPriority
import com.rafaelpaula.beamdocs.core.file.PdfPageResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentEditingBaseAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrPanelPosition
import com.rafaelpaula.beamdocs.documents.ui.detail.openDetailDocument
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot

@OptIn(ExperimentalCoroutinesApi::class)
class PdfViewerViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `cancel conditional preload before delay prevents session open`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader()
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.startConditionalPreload(documentId = 10L, pdfPath = "secure-ref")
        viewModel.cancelConditionalPreload()
        advanceTimeBy(500L)
        runCurrent()

        assertTrue(loader.openCalls.isEmpty())
    }

    @Test
    fun `conditional preload opens document and renders first page after delay`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader()
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.startConditionalPreload(documentId = 10L, pdfPath = "secure-ref")
        advanceTimeBy(400L)
        runCurrent()

        assertEquals(listOf(10L to "secure-ref"), loader.openCalls)
        assertEquals(
            listOf(RenderCall(documentId = 10L, pageIndex = 0, priority = PdfPageRenderPriority.DELAYED_PRELOAD)),
            loader.renderCalls
        )
        assertEquals(2, viewModel.uiState.value.pageCount)
        assertEquals(
            PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED),
            viewModel.uiState.value.slots[0]
        )
    }

    /**
     * podglad-b P5, P5-AC4: Retry renders that page once, at the width asked for; a failure again leaves
     * the page in its typed error, retryable, and the next retry's success replaces it.
     */
    @Test
    fun `retry renders that page once, a second failure stays retryable and a success replaces it`() = runTest(dispatcher) {
        val bitmap = mock<Bitmap>()
        val loader = FakePdfViewerPageLoader(openResult = PdfPageOpenResult.Success(pageCount = 4, reusedSession = false))
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())
        viewModel.openDocument(documentId = 10L, pdfPath = "secure-ref")
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 2, targetWidthPx = 900)
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED), viewModel.uiState.value.slots[2])

        loader.renderCalls.clear()
        loader.nextRender = { page -> PdfPageResult.Error(page, PdfViewerPageRenderError.RENDER_FAILED) }
        viewModel.retryPage(pageIndex = 2, targetWidthPx = 900)
        runCurrent()
        assertEquals(listOf(RenderCall(documentId = 10L, pageIndex = 2, priority = PdfPageRenderPriority.VISIBLE)), loader.renderCalls)
        assertEquals(PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED), viewModel.uiState.value.slots[2])

        loader.renderCalls.clear()
        loader.nextRender = { page -> PdfPageResult.Ready(pageIndex = page, bitmap = bitmap, fromCache = false) }
        viewModel.retryPage(pageIndex = 2, targetWidthPx = 900)
        runCurrent()
        assertEquals(listOf(RenderCall(documentId = 10L, pageIndex = 2, priority = PdfPageRenderPriority.VISIBLE)), loader.renderCalls)
        assertSame(bitmap, (viewModel.uiState.value.slots[2] as PdfViewerPageSlot.Ready).bitmap)
    }

    /**
     * podglad-b P5, P5-AC4 (round 2 F27): leaving Detail while a retry is still rendering closes the
     * session through the view model's lifecycle, and the late page reaches neither that state nor the
     * next entry, which opens and renders afresh.
     */
    @Test
    fun `leaving Detail during a suspended retry closes the session and shows nothing late`() = runTest(dispatcher) {
        val late = CompletableDeferred<PdfPageResult>()
        val loader = FakePdfViewerPageLoader(openResult = PdfPageOpenResult.Success(pageCount = 4, reusedSession = false))
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())
        viewModel.openDetailEntry()
        runCurrent()
        loader.nextRender = { late.await() }
        viewModel.retryPage(pageIndex = 0, targetWidthPx = 900)
        runCurrent()

        ViewModelStore().apply { put("viewer", viewModel) }.clear()
        runCurrent()
        late.complete(PdfPageResult.Ready(pageIndex = 0, bitmap = mock(), fromCache = false))
        runCurrent()

        assertEquals(listOf(10L), loader.closeViewerSessionCalls)
        assertTrue(viewModel.uiState.value.slots.values.none { it is PdfViewerPageSlot.Ready })

        loader.nextRender = null
        val next = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())
        next.openDetailEntry()
        runCurrent()
        assertEquals(PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED), next.uiState.value.slots[0])
    }

    @Test
    fun `open document error becomes safe viewer error`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Error(PdfViewerSessionError.OPEN_FAILED)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.openDocument(documentId = 10L, pdfPath = "secure-ref")
        runCurrent()

        assertEquals(PdfViewerSessionError.OPEN_FAILED, viewModel.uiState.value.viewerError)
        assertEquals(0, viewModel.uiState.value.pageCount)
    }

    @Test
    fun `background or app lock cancels preload and closes active document`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader()
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.startConditionalPreload(documentId = 10L, pdfPath = "secure-ref")
        advanceTimeBy(400L)
        runCurrent()
        viewModel.onBackgroundedOrLocked()
        runCurrent()

        assertEquals(1, loader.purgeCalls)
        assertTrue(viewModel.uiState.value.slots.isEmpty())
    }

    @Test
    fun `restore after background reopens document at last visible page`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val resolver = FakePdfViewerDocumentResolver(
            document = PdfViewerDocument(
                id = 10L,
                fileName = "document.pdf",
                displayName = "Document",
                pdfPath = "secure-ref",
                thumbnailUri = null,
                pageCount = 5
            )
        )
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())

        viewModel.loadDocument(documentId = 10L)
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 3, targetWidthPx = 900)
        runCurrent()
        viewModel.onBackgroundedOrLocked()
        runCurrent()
        viewModel.restoreAfterBackgroundIfNeeded()
        runCurrent()

        assertEquals(1, loader.purgeCalls)
        assertEquals(listOf(10L to "secure-ref", 10L to "secure-ref"), loader.openCalls)
        assertEquals(3, viewModel.uiState.value.visiblePage)
        assertEquals(3, viewModel.uiState.value.pageScrollRequest?.pageIndex)
        assertTrue(
            loader.renderCalls.any {
                it.documentId == 10L &&
                    it.pageIndex == 3 &&
                    it.priority == PdfPageRenderPriority.VISIBLE
            }
        )
    }

    @Test
    fun `stale open after UI detach closes repository session without publishing state`() = runTest(dispatcher) {
        val openResult = CompletableDeferred<PdfPageOpenResult>()
        val loader = FakePdfViewerPageLoader(openResultDeferred = openResult)
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.openDocument(documentId = 10L, pdfPath = "secure-ref")
        runCurrent()
        viewModel.onBackgroundedOrLocked()
        runCurrent()

        openResult.complete(PdfPageOpenResult.Success(pageCount = 5, reusedSession = false))
        runCurrent()

        assertEquals(1, loader.purgeCalls)
        assertEquals(listOf(10L), loader.closeViewerSessionCalls)
        assertEquals(0, viewModel.uiState.value.pageCount)
        assertTrue(viewModel.uiState.value.slots.isEmpty())
    }

    @Test
    fun `loading the same active document keeps renderer session and visible page`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val resolver = FakePdfViewerDocumentResolver(
            document = PdfViewerDocument(
                id = 10L,
                fileName = "document.pdf",
                displayName = "Document",
                pdfPath = "secure-ref",
                thumbnailUri = null,
                pageCount = 5
            )
        )
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())

        viewModel.loadDocument(documentId = 10L)
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 2, targetWidthPx = 900)
        runCurrent()
        viewModel.loadDocument(documentId = 10L)
        runCurrent()

        assertEquals(listOf(10L to "secure-ref"), loader.openCalls)
        assertEquals(2, viewModel.uiState.value.visiblePage)
    }

    @Test
    fun `OCR panel motion state does not reopen or rerender the active PDF document`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())
        val viewerState = DocumentViewerState(OcrPanelPositionRetainer())

        viewModel.openDocument(documentId = 10L, pdfPath = "secure-ref")
        runCurrent()
        val openCallsAfterFirstFrame = loader.openCalls.toList()
        val renderCallsAfterFirstFrame = loader.renderCalls.toList()

        viewerState.onEvent(DocumentViewerEvent.ShowOcr)
        viewerState.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Expanded))
        viewerState.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Half))
        viewerState.onEvent(DocumentViewerEvent.CollapseOcr)
        viewerState.beginPredictiveBack()
        viewerState.updatePredictiveBack(0.8f)
        viewerState.cancelPredictiveBack()
        runCurrent()

        assertEquals(openCallsAfterFirstFrame, loader.openCalls)
        assertEquals(renderCallsAfterFirstFrame, loader.renderCalls)
        assertEquals(0, viewModel.uiState.value.visiblePage)
    }

    @Test
    fun `visible page change cancels stale prefetch and keeps latest request`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.openDocument(documentId = 10L, pdfPath = "secure-ref")
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 1, targetWidthPx = 900)
        viewModel.onVisiblePageChanged(pageIndex = 2, targetWidthPx = 900)
        runCurrent()

        assertEquals(PrefetchCall(documentId = 10L, visiblePageIndex = 2, targetWidthPx = 900), loader.prefetchCalls.last())
    }

    @Test
    fun `empty composed page render request loads page without changing visible page`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.openDocument(documentId = 10L, pdfPath = "secure-ref")
        runCurrent()
        viewModel.onPageNeedsRender(pageIndex = 3, targetWidthPx = 900)
        runCurrent()

        assertEquals(0, viewModel.uiState.value.visiblePage)
        assertTrue(
            loader.renderCalls.any {
                it.documentId == 10L &&
                    it.pageIndex == 3 &&
                    it.priority == PdfPageRenderPriority.ADJACENT_PREFETCH
            }
        )
    }

    @Test
    fun `rerendering visible ready page keeps current bitmap until replacement arrives`() = runTest(dispatcher) {
        val bitmap = mock<Bitmap>()
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false),
            renderResult = PdfPageResult.Ready(pageIndex = 0, bitmap = bitmap, fromCache = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.openDocument(documentId = 10L, pdfPath = "secure-ref")
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 0, targetWidthPx = 900)

        val slot = viewModel.uiState.value.slots[0]
        assertTrue(slot is PdfViewerPageSlot.Ready)
        assertSame(bitmap, (slot as PdfViewerPageSlot.Ready).bitmap)
    }

    @Test
    fun `entering detail at the predicted width renders page zero once`() = runTest(dispatcher) {
        // Slice 3: the initial open and the on-screen measurement use the same
        // (bucketed) width, so the measurement-driven render deduplicates and
        // the loader renders page 0 exactly once.
        val bitmap = mock<Bitmap>()
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 3, reusedSession = false),
            renderResult = PdfPageResult.Ready(pageIndex = 0, bitmap = bitmap, fromCache = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.openDocument(documentId = 10L, pdfPath = "secure-ref", targetWidthPx = 1100)
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 0, targetWidthPx = 1100)
        runCurrent()

        assertEquals(
            listOf(RenderCall(10L, 0, PdfPageRenderPriority.VISIBLE)),
            loader.renderCalls
        )
    }

    @Test
    fun `prediction miss triggers a second render by design`() = runTest(dispatcher) {
        // DOCUMENT_OPEN_PERFORMANCE_PLAN §6.4: when the measured width differs
        // from the predicted width, page 0 renders again at the measured width.
        // This is the pre-change fallback, by design — it must NOT be "fixed"
        // into a dedup.
        val bitmap = mock<Bitmap>()
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 3, reusedSession = false),
            renderResult = PdfPageResult.Ready(pageIndex = 0, bitmap = bitmap, fromCache = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.openDocument(documentId = 10L, pdfPath = "secure-ref", targetWidthPx = 1100)
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 0, targetWidthPx = 1000)
        runCurrent()

        assertEquals(
            listOf(
                RenderCall(10L, 0, PdfPageRenderPriority.VISIBLE),
                RenderCall(10L, 0, PdfPageRenderPriority.VISIBLE)
            ),
            loader.renderCalls
        )
    }

    @Test
    fun `openDetailEntryDocument opens the document without a second row read`() = runTest(dispatcher) {
        // Slice 2 (F3, §5.5): Detail already resolved the row, so opening a
        // resolved document must NOT go back to the resolver.
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 3, reusedSession = false)
        )
        val resolver = FakePdfViewerDocumentResolver()
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())

        viewModel.openDetailEntryDocument(
            documentId = 10L,
            pdfPath = "secure-ref",
            displayName = "Document",
            fileName = "document.pdf",
            thumbnailUri = "thumb-ref",
            pageCount = 3,
            targetWidthPx = 900
        )
        runCurrent()

        assertEquals(0, resolver.getDocumentCalls)
        assertEquals(listOf(10L to "secure-ref"), loader.openCalls)
        assertEquals(3, viewModel.uiState.value.pageCount)
    }

    @Test
    fun `openDetailEntryDocument publishes title and thumbnail from the passed fields`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 3, reusedSession = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.openDetailEntryDocument(
            documentId = 10L,
            pdfPath = "secure-ref",
            displayName = "Document",
            fileName = "document.pdf",
            thumbnailUri = "thumb-ref",
            pageCount = 3,
            targetWidthPx = 900
        )
        runCurrent()

        assertEquals("Document", viewModel.uiState.value.documentTitle)
        assertEquals("thumb-ref", viewModel.uiState.value.thumbnailUri)
    }

    @Test
    fun `restore after background still works after openDetailEntryDocument`() = runTest(dispatcher) {
        // The fallback path (loadDocument via resolver) must stay intact: after
        // opening a resolved document, backgrounding and restoring reopens the
        // session at the last visible page.
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val resolver = FakePdfViewerDocumentResolver(
            document = PdfViewerDocument(
                id = 10L,
                fileName = "document.pdf",
                displayName = "Document",
                pdfPath = "secure-ref",
                thumbnailUri = null,
                pageCount = 5
            )
        )
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())

        viewModel.openDetailEntryDocument(
            documentId = 10L,
            pdfPath = "secure-ref",
            displayName = "Document",
            fileName = "document.pdf",
            thumbnailUri = null,
            pageCount = 5,
            targetWidthPx = 900
        )
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 3, targetWidthPx = 900)
        runCurrent()
        viewModel.onBackgroundedOrLocked()
        runCurrent()
        viewModel.restoreAfterBackgroundIfNeeded()
        runCurrent()

        assertEquals(1, resolver.getDocumentCalls)
        assertEquals(listOf(10L to "secure-ref", 10L to "secure-ref"), loader.openCalls)
        assertEquals(3, viewModel.uiState.value.visiblePage)
        assertEquals(3, viewModel.uiState.value.pageScrollRequest?.pageIndex)
    }

    @Test
    fun `a Detail route composed again after App Lock keeps the page restore brought back`() = runTest(dispatcher) {
        // App Lock removes the nav host, so the route comes back with its remembered state
        // cleared and asks to open again. The lifecycle observer restores first here.
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(document = detailDocument()), FakeEditingBase())
        viewModel.openDetailEntry()
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 2, targetWidthPx = 900)
        runCurrent()
        viewModel.onBackgroundedOrLocked()
        runCurrent()

        viewModel.restoreAfterBackgroundIfNeeded()
        runCurrent()
        viewModel.openDetailEntry()
        runCurrent()

        assertEquals(2, viewModel.uiState.value.visiblePage)
        assertEquals(2, viewModel.uiState.value.pageScrollRequest?.pageIndex)
        assertEquals(listOf(10L to "secure-ref", 10L to "secure-ref"), loader.openCalls)
    }

    @Test
    fun `a Detail route asking to open again before restore still lands on the restored page`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(document = detailDocument()), FakeEditingBase())
        viewModel.openDetailEntry()
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 2, targetWidthPx = 900)
        runCurrent()
        viewModel.onBackgroundedOrLocked()
        runCurrent()

        viewModel.openDetailEntry()
        runCurrent()
        viewModel.restoreAfterBackgroundIfNeeded()
        runCurrent()

        assertEquals(2, viewModel.uiState.value.visiblePage)
        assertEquals(2, viewModel.uiState.value.pageScrollRequest?.pageIndex)
        assertEquals(listOf(10L to "secure-ref", 10L to "secure-ref"), loader.openCalls)
    }

    @Test
    fun `the first Detail entry opens on the page it asks for`() = runTest(dispatcher) {
        // A document opened to be signed starts on its last page.
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(), FakeEditingBase())

        viewModel.openDetailEntry(initialPage = 4)
        runCurrent()

        assertEquals(4, viewModel.uiState.value.visiblePage)
        assertEquals(listOf(10L to "secure-ref"), loader.openCalls)
    }

    @Test
    fun `Detail entry gives the session the thumbnail it arrived with and keeps it over the background`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(detailDocument()), FakeEditingBase())

        // Detail reads its row without a readable thumbnail; the list's handoff supplies one.
        viewModel.openDetailDocument(
            document = detailUiModel(thumbnailUri = null),
            pdfPath = "secure-ref",
            initialPage = 0,
            targetWidthPx = 900,
            entryThumbnailUri = "cache/handoff-thumbnail.jpg"
        )
        runCurrent()
        assertEquals("cache/handoff-thumbnail.jpg", viewModel.uiState.value.thumbnailUri)

        // The page is dropped in the background, the thumbnail that stands in for it is not.
        viewModel.onBackgroundedOrLocked()
        runCurrent()
        assertEquals(emptyMap<Int, PdfViewerPageSlot>(), viewModel.uiState.value.slots)
        assertEquals("cache/handoff-thumbnail.jpg", viewModel.uiState.value.thumbnailUri)
    }

    @Test
    fun `Detail row's own readable thumbnail wins over the entry one`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val viewModel = PdfViewerViewModel(loader, FakePdfViewerDocumentResolver(detailDocument()), FakeEditingBase())

        viewModel.openDetailDocument(
            document = detailUiModel(thumbnailUri = "cache/row-thumbnail.jpg"),
            pdfPath = "secure-ref",
            initialPage = 0,
            targetWidthPx = 900,
            entryThumbnailUri = "cache/handoff-thumbnail.jpg"
        )
        runCurrent()

        assertEquals("cache/row-thumbnail.jpg", viewModel.uiState.value.thumbnailUri)
    }

    @Test
    fun `a Detail path retired before the viewer opened it is resolved once and reopened`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false),
            openResultsByPath = mapOf("secure-ref" to PdfPageOpenResult.Error(PdfViewerSessionError.SOURCE_UNAVAILABLE))
        )
        val resolver = FakePdfViewerDocumentResolver(document = detailDocument().copy(pdfPath = "saved-ref"))
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())
        val events = mutableListOf<PdfViewerEvent>()
        val collector = backgroundScope.launch { viewModel.events.collect { events += it } }

        viewModel.openDetailEntry(initialPage = 2)
        runCurrent()
        viewModel.onShareClick()
        runCurrent()

        assertEquals(1, resolver.getDocumentCalls)
        assertEquals(listOf(10L to "secure-ref", 10L to "saved-ref"), loader.openCalls)
        assertNull(viewModel.uiState.value.viewerError)
        assertEquals(5, viewModel.uiState.value.pageCount)
        assertEquals(2, viewModel.uiState.value.visiblePage)
        assertEquals("saved-ref", (events.single() as PdfViewerEvent.ShareDocument).document.currentPdfPath)
        collector.cancel()
    }

    @Test
    fun `a path that is still gone after resolving again shows the open error without a second resolve`() = runTest(dispatcher) {
        val gone = PdfPageOpenResult.Error(PdfViewerSessionError.SOURCE_UNAVAILABLE)
        val loader = FakePdfViewerPageLoader(openResultsByPath = mapOf("secure-ref" to gone, "saved-ref" to gone))
        val resolver = FakePdfViewerDocumentResolver(document = detailDocument().copy(pdfPath = "saved-ref"))
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())

        viewModel.openDetailEntry()
        runCurrent()

        assertEquals(1, resolver.getDocumentCalls)
        assertEquals(listOf(10L to "secure-ref", 10L to "saved-ref"), loader.openCalls)
        assertEquals(PdfViewerSessionError.SOURCE_UNAVAILABLE, viewModel.uiState.value.viewerError)
    }

    @Test
    fun `the same path or a renderer failure is not reopened`() = runTest(dispatcher) {
        val sameLoader = FakePdfViewerPageLoader(openResult = PdfPageOpenResult.Error(PdfViewerSessionError.SOURCE_UNAVAILABLE))
        val sameResolver = FakePdfViewerDocumentResolver(document = detailDocument())
        val same = PdfViewerViewModel(sameLoader, sameResolver, FakeEditingBase())
        same.openDetailEntry()
        runCurrent()
        assertEquals(1, sameResolver.getDocumentCalls)
        assertEquals(listOf(10L to "secure-ref"), sameLoader.openCalls)
        assertEquals(PdfViewerSessionError.SOURCE_UNAVAILABLE, same.uiState.value.viewerError)

        val brokenLoader = FakePdfViewerPageLoader(openResult = PdfPageOpenResult.Error(PdfViewerSessionError.OPEN_FAILED))
        val brokenResolver = FakePdfViewerDocumentResolver(document = detailDocument().copy(pdfPath = "saved-ref"))
        val broken = PdfViewerViewModel(brokenLoader, brokenResolver, FakeEditingBase())
        broken.openDetailEntry()
        runCurrent()
        assertEquals(0, brokenResolver.getDocumentCalls)
        assertEquals(listOf(10L to "secure-ref"), brokenLoader.openCalls)
        assertEquals(PdfViewerSessionError.OPEN_FAILED, broken.uiState.value.viewerError)
    }

    @Test
    fun `the original opens on the page in view and every reopen reads the version shown`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val resolver = FakePdfViewerDocumentResolver(
            document = detailDocument(),
            original = detailDocument().copy(pdfPath = "original-ref")
        )
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())
        viewModel.openDetailEntry()
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 3, targetWidthPx = 900)
        runCurrent()

        viewModel.showVersion(10L, PdfViewerVersion.ORIGINAL)
        runCurrent()
        assertEquals(PdfViewerVersion.ORIGINAL, viewModel.version.value)
        assertEquals(10L to "original-ref", loader.openCalls.last())
        assertEquals(3, viewModel.uiState.value.visiblePage)

        // App Lock or the background drops the session; the resume must not bring back the current file.
        viewModel.onBackgroundedOrLocked()
        runCurrent()
        viewModel.restoreAfterBackgroundIfNeeded()
        runCurrent()
        assertEquals(10L to "original-ref", loader.openCalls.last())
        assertEquals(listOf(PdfViewerVersion.ORIGINAL, PdfViewerVersion.ORIGINAL), resolver.versions)

        viewModel.showVersion(10L, PdfViewerVersion.CURRENT)
        runCurrent()
        assertEquals(PdfViewerVersion.CURRENT, viewModel.version.value)
        assertEquals(10L to "secure-ref", loader.openCalls.last())
        assertEquals(3, viewModel.uiState.value.visiblePage)
    }

    /**
     * The R5 RESTART defect: the editor drew its elements over the current file, which already
     * carries them, so after a cold reopen every saved element showed twice.
     */
    @Test
    fun `editing draws on the source and a save or exit returns to the current file`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val resolver = FakePdfViewerDocumentResolver(
            document = detailDocument(),
            original = detailDocument().copy(pdfPath = "source-ref")
        )
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())
        viewModel.openDetailEntry()
        runCurrent()

        viewModel.onEditingChanged(10L, editing = true)
        runCurrent()
        assertEquals(PdfViewerVersion.EDITING_BASE, viewModel.version.value)
        assertEquals(10L to "source-ref", loader.openCalls.last())

        viewModel.onRevisionSaved(10L)
        runCurrent()
        assertEquals(PdfViewerVersion.CURRENT, viewModel.version.value)
        assertEquals(10L to "secure-ref", loader.openCalls.last())

        viewModel.onEditingChanged(10L, editing = true)
        runCurrent()
        viewModel.onEditingChanged(10L, editing = false)
        runCurrent()
        assertEquals(PdfViewerVersion.CURRENT, viewModel.version.value)
        assertEquals(10L to "secure-ref", loader.openCalls.last())
    }

    @Test
    fun `closing an editor that is not open leaves the explicit original alone`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val resolver = FakePdfViewerDocumentResolver(
            document = detailDocument(),
            original = detailDocument().copy(pdfPath = "original-ref")
        )
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())
        viewModel.openDetailEntry()
        runCurrent()
        viewModel.showVersion(10L, PdfViewerVersion.ORIGINAL)
        runCurrent()

        // A rotation composes the editor entry again with editing off.
        viewModel.onEditingChanged(10L, editing = false)
        runCurrent()

        assertEquals(PdfViewerVersion.ORIGINAL, viewModel.version.value)
        assertEquals(10L to "original-ref", loader.openCalls.last())
    }

    @Test
    fun `showing the version already shown opens nothing`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false)
        )
        val resolver = FakePdfViewerDocumentResolver(document = detailDocument())
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())
        viewModel.openDetailEntry()
        runCurrent()

        viewModel.showVersion(10L, PdfViewerVersion.CURRENT)
        runCurrent()

        assertEquals(0, resolver.getDocumentCalls)
        assertEquals(listOf(10L to "secure-ref"), loader.openCalls)
    }

    /** Page tools R3a, AC5: the derived base lives only while editing. */
    @Test
    fun `the editing base is released when editing ends, after a save and when the view model is cleared`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false))
        val resolver = FakePdfViewerDocumentResolver(document = detailDocument(), original = detailDocument().copy(pdfPath = "base-ref"))
        val editingBase = FakeEditingBase()
        val viewModel = PdfViewerViewModel(loader, resolver, editingBase)
        viewModel.openDetailEntry()
        runCurrent()

        viewModel.onEditingChanged(10L, editing = true)
        runCurrent()
        assertEquals(emptyList<Long>(), editingBase.released)
        viewModel.onEditingChanged(10L, editing = false)
        runCurrent()
        assertEquals(listOf(10L), editingBase.released)

        viewModel.onEditingChanged(10L, editing = true)
        runCurrent()
        viewModel.onRevisionSaved(10L)
        runCurrent()
        assertEquals(listOf(10L, 10L), editingBase.released)

        // Editing that ends on another version still releases its base.
        viewModel.onEditingChanged(10L, editing = true)
        runCurrent()
        viewModel.showVersion(10L, PdfViewerVersion.ORIGINAL)
        runCurrent()
        viewModel.onEditingChanged(10L, editing = false)
        runCurrent()
        assertEquals(PdfViewerVersion.ORIGINAL, viewModel.version.value)
        assertEquals(listOf(10L, 10L, 10L), editingBase.released)

        viewModel.onEditingChanged(10L, editing = true)
        runCurrent()
        ViewModelStore().apply { put("viewer", viewModel) }.clear()
        assertEquals(listOf(10L, 10L, 10L, 10L), editingBase.released)
    }

    /**
     * Page tools R3a, AC11: the editing base never leaves the app. While it is shown, share, print and
     * open-with get the current file, also after the base was gone and resolved again, and after a
     * resume from the background.
     */
    @Test
    fun `external actions get the current file while the editing base is shown, also after resolving again`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(
            openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false),
            openResultsByPath = mapOf("base-1" to PdfPageOpenResult.Error(PdfViewerSessionError.SOURCE_UNAVAILABLE))
        )
        val resolver = EditingBaseSequenceResolver(listOf("base-1", "base-2"))
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())
        val events = mutableListOf<PdfViewerEvent>()
        val collector = backgroundScope.launch { viewModel.events.collect { events += it } }
        viewModel.openDetailEntry()
        runCurrent()

        viewModel.onEditingChanged(10L, editing = true)
        runCurrent()
        assertEquals(listOf(10L to "secure-ref", 10L to "base-1", 10L to "base-2"), loader.openCalls)
        viewModel.allExternalActions()
        runCurrent()

        viewModel.onBackgroundedOrLocked()
        runCurrent()
        viewModel.restoreAfterBackgroundIfNeeded()
        runCurrent()
        assertEquals(10L to "base-2", loader.openCalls.last())
        viewModel.allExternalActions()
        runCurrent()

        assertEquals(8, events.size)
        assertEquals(List(8) { "secure-ref" }, events.map { it.externalPath() })
        collector.cancel()
    }

    /**
     * Page tools R3a, AC8 at app level: App Lock refuses the editing-base request made before the
     * wipe; the resume after unlock asks again, so the viewer shows a freshly built base, not an
     * open failure.
     */
    @Test
    fun `an editing base request refused by the app lock wipe is asked again on resume`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(openResult = PdfPageOpenResult.Success(pageCount = 5, reusedSession = false))
        val stale = CompletableDeferred<PdfViewerDocument?>()
        val resolver = object : PdfViewerDocumentResolver {
            val editingBaseRequests = mutableListOf<Int>()
            override suspend fun getDocument(documentId: Long, version: PdfViewerVersion): PdfViewerDocument? =
                if (version != PdfViewerVersion.EDITING_BASE) {
                    detailDocument()
                } else {
                    editingBaseRequests += editingBaseRequests.size
                    if (editingBaseRequests.size == 1) {
                        stale.await()
                    } else {
                        detailDocument().copy(pdfPath = "base-fresh", isEditingBase = true, currentFilePath = "secure-ref")
                    }
                }
        }
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase())
        viewModel.openDetailEntry()
        runCurrent()

        viewModel.onEditingChanged(10L, editing = true)
        runCurrent()
        viewModel.onBackgroundedOrLocked()
        runCurrent()
        stale.complete(null)
        runCurrent()
        viewModel.restoreAfterBackgroundIfNeeded()
        runCurrent()

        assertEquals(2, resolver.editingBaseRequests.size)
        assertEquals(10L to "base-fresh", loader.openCalls.last())
        assertNull(viewModel.uiState.value.viewerError)
        assertEquals(PdfViewerVersion.EDITING_BASE, viewModel.version.value)
    }

    /** Page tools R3a, AC12 (K3 row 3): with layout 3-1-2 a version switch keeps the same page. */
    @Test
    fun `switching between the original and the display order keeps the page in view`() = runTest(dispatcher) {
        val loader = FakePdfViewerPageLoader(openResult = PdfPageOpenResult.Success(pageCount = 3, reusedSession = false))
        val resolver = FakePdfViewerDocumentResolver(document = detailDocument(), original = detailDocument().copy(pdfPath = "original-ref"))
        val viewModel = PdfViewerViewModel(loader, resolver, FakeEditingBase(layout = LAYOUT_3_1_2))
        viewModel.openDetailEntry()
        runCurrent()
        viewModel.onVisiblePageChanged(pageIndex = 1, targetWidthPx = 900)
        runCurrent()

        // Displayed page 2 is source page 1 (index 0).
        viewModel.showVersion(10L, PdfViewerVersion.ORIGINAL)
        runCurrent()
        assertEquals(0, viewModel.uiState.value.visiblePage)
        viewModel.showVersion(10L, PdfViewerVersion.CURRENT)
        runCurrent()
        assertEquals(1, viewModel.uiState.value.visiblePage)
        viewModel.showVersion(10L, PdfViewerVersion.EDITING_BASE)
        runCurrent()
        assertEquals(1, viewModel.uiState.value.visiblePage)
        viewModel.showVersion(10L, PdfViewerVersion.ORIGINAL)
        runCurrent()
        assertEquals(0, viewModel.uiState.value.visiblePage)
    }

    @Test
    fun `resolver opens the original only through its own purpose and never stands it in for current`() = runTest(dispatcher) {
        val repository = mock<DocumentQueries> {
            onBlocking { getDocumentSnapshot(10L, true) } doReturn DocumentItem(
                id = 10L,
                fileName = "document.pdf",
                thumbnailUri = "cache/current-thumbnail.jpg",
                createdAt = 0L,
                pageCount = 5,
                pdfPath = "secure/current.bdpdf",
                revision = 2
            )
        }
        val access = mock<DocumentPdfAccess> {
            onBlocking { pdfPath(10L, DocumentPdfPurpose.ORIGINAL_PREVIEW) } doReturn "secure/original.bdpdf"
            }
        val resolver = RepositoryPdfViewerDocumentResolver(repository, access, FakeEditingBase(path = "secure/source.bdpdf"))

        val base = resolver.getDocument(10L, PdfViewerVersion.EDITING_BASE)
        assertEquals("secure/source.bdpdf", base?.pdfPath)
        assertNull(base?.thumbnailUri)
        // R3a, AC11: external actions on the editing base get the current file.
        assertEquals("secure/current.bdpdf", base?.externalPdfPath)
        assertEquals("secure/current.bdpdf", base?.toDomainDocument()?.currentPdfPath)

        val original = resolver.getDocument(10L, PdfViewerVersion.ORIGINAL)
        assertEquals("secure/original.bdpdf", original?.pdfPath)
        // The thumbnail pictures the current file, so it does not stand in for the original's page.
        assertNull(original?.thumbnailUri)
        assertEquals("secure/current.bdpdf", resolver.getDocument(10L, PdfViewerVersion.CURRENT)?.pdfPath)

        val noOriginal = mock<DocumentPdfAccess>()
        assertNull(RepositoryPdfViewerDocumentResolver(repository, noOriginal, FakeEditingBase()).getDocument(10L, PdfViewerVersion.ORIGINAL))
    }

    @Test
    fun `resolver hands the viewer the resolved path, not the stored column value`() = runTest(dispatcher) {
        val repository = mock<DocumentQueries> {
            onBlocking { getDocumentSnapshot(10L, true) } doReturn DocumentItem(
                id = 10L,
                fileName = "document.pdf",
                fileUri = "pdf:11111111-1111-4111-8111-111111111111",
                thumbnailUri = null,
                createdAt = 0L,
                pageCount = 5,
                pdfPath = "secure/document.bdpdf"
            )
        }

        val document = RepositoryPdfViewerDocumentResolver(repository, mock(), FakeEditingBase()).getDocument(10L)

        assertEquals("secure/document.bdpdf", document?.pdfPath)
    }

    @Test
    fun `resolver reports no document when the artifact has no resolved path`() = runTest(dispatcher) {
        val repository = mock<DocumentQueries> {
            onBlocking { getDocumentSnapshot(10L, true) } doReturn DocumentItem(
                id = 10L,
                fileName = "document.pdf",
                fileUri = "pdf:11111111-1111-4111-8111-111111111111",
                thumbnailUri = null,
                createdAt = 0L,
                pageCount = 5,
                isFileAvailable = false,
                pdfPath = null
            )
        }

        assertNull(RepositoryPdfViewerDocumentResolver(repository, mock(), FakeEditingBase()).getDocument(10L))
    }

    @Test
    fun `resolver hands the viewer a readable thumbnail for the page placeholder`() = runTest(dispatcher) {
        val repository = mock<DocumentQueries> {
            onBlocking { getDocumentSnapshot(10L, true) } doReturn DocumentItem(
                id = 10L,
                fileName = "document.pdf",
                fileUri = "pdf:11111111-1111-4111-8111-111111111111",
                thumbnailUri = "cache/readable-thumbnail.jpg",
                createdAt = 0L,
                pageCount = 5,
                pdfPath = "secure/document.bdpdf"
            )
        }

        val document = RepositoryPdfViewerDocumentResolver(repository, mock(), FakeEditingBase()).getDocument(10L)

        assertEquals("cache/readable-thumbnail.jpg", document?.thumbnailUri)
    }
}

private fun detailUiModel(thumbnailUri: String?) = DocumentDetailUiModel(
    id = 10L,
    fileName = "document.pdf",
    displayName = "Document",
    formattedDate = "01 Mar 2026, 10:00",
    pageCount = 5,
    thumbnailUri = thumbnailUri,
    fileUri = "pdf:11111111-1111-4111-8111-111111111111",
    ocrStatus = OcrStatus.DONE,
    extractedText = null
)

private fun detailDocument() = PdfViewerDocument(
    id = 10L,
    fileName = "document.pdf",
    displayName = "Document",
    pdfPath = "secure-ref",
    thumbnailUri = null,
    pageCount = 5
)

private fun PdfViewerViewModel.openDetailEntry(initialPage: Int = 0) = openDetailEntryDocument(
    documentId = 10L,
    pdfPath = "secure-ref",
    displayName = "Document",
    fileName = "document.pdf",
    thumbnailUri = null,
    pageCount = 5,
    initialPage = initialPage,
    targetWidthPx = 900
)

private class FakePdfViewerDocumentResolver(
    private val document: PdfViewerDocument? = null,
    private val original: PdfViewerDocument? = null
) : PdfViewerDocumentResolver {
    var getDocumentCalls = 0
        private set
    val versions = mutableListOf<PdfViewerVersion>()

    override suspend fun getDocument(documentId: Long, version: PdfViewerVersion): PdfViewerDocument? {
        getDocumentCalls += 1
        versions += version
        val chosen = if (version == PdfViewerVersion.CURRENT) document else original
        return chosen?.takeIf { it.id == documentId }
    }
}

private val LAYOUT_3_1_2 = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 0, 0)))

private class FakeEditingBase(
    private val path: String? = null,
    private val layout: PageLayout? = null
) : DocumentEditingBaseAccess {
    val released = mutableListOf<Long>()

    override suspend fun pdfPath(documentId: Long): String? = path
    override suspend fun <T> withPdf(documentId: Long, block: suspend (File) -> T): DocumentPdfReadResult<T> =
        throw UnsupportedOperationException()
    override suspend fun committedLayout(documentId: Long): PageLayout? = layout
    override fun release(documentId: Long) {
        released += documentId
    }
}

/** The current file, and editing bases that change on each resolve (a wiped base built again). */
private class EditingBaseSequenceResolver(private val basePaths: List<String>) : PdfViewerDocumentResolver {
    private var resolvedBases = 0

    override suspend fun getDocument(documentId: Long, version: PdfViewerVersion): PdfViewerDocument? = when (version) {
        PdfViewerVersion.EDITING_BASE -> {
            val path = basePaths[resolvedBases.coerceAtMost(basePaths.lastIndex)]
            resolvedBases += 1
            detailDocument().copy(pdfPath = path, isEditingBase = true, currentFilePath = "secure-ref")
        }
        else -> detailDocument()
    }
}

private fun PdfViewerViewModel.allExternalActions() {
    onShareClick()
    onSharePress()
    onPrintClick()
    onOpenExternallyClick()
}

private fun PdfViewerEvent.externalPath(): String? = when (this) {
    is PdfViewerEvent.ShareDocument -> document.currentPdfPath
    is PdfViewerEvent.PrepareShareDocument -> document.currentPdfPath
    is PdfViewerEvent.PrintDocument -> document.currentPdfPath
    is PdfViewerEvent.OpenExternally -> document.currentPdfPath
    is PdfViewerEvent.ShowError -> null
}

private class FakePdfViewerPageLoader(
    private val openResult: PdfPageOpenResult = PdfPageOpenResult.Success(
        pageCount = 2,
        reusedSession = false
    ),
    private val openResultDeferred: CompletableDeferred<PdfPageOpenResult>? = null,
    private val openResultsByPath: Map<String, PdfPageOpenResult> = emptyMap(),
    private val renderResult: PdfPageResult = PdfPageResult.Error(0, PdfViewerPageRenderError.RENDER_FAILED)
) : PdfViewerPageLoader {
    val openCalls = mutableListOf<Pair<Long, String>>()
    val renderCalls = mutableListOf<RenderCall>()
    val prefetchCalls = mutableListOf<PrefetchCall>()
    val closeCalls = mutableListOf<Long>()
    val closeViewerSessionCalls = mutableListOf<Long>()
    var purgeCalls = 0

    override suspend fun openDocument(documentId: Long, pdfPath: String): PdfPageOpenResult {
        openCalls += documentId to pdfPath
        return openResultDeferred?.await() ?: openResultsByPath[pdfPath] ?: openResult
    }

    override suspend fun renderPage(
        documentId: Long,
        pageIndex: Int,
        targetWidthPx: Int,
        priority: PdfPageRenderPriority
    ): PdfPageResult {
        renderCalls += RenderCall(documentId, pageIndex, priority)
        return nextRender?.invoke(pageIndex) ?: renderResult
    }

    /** What the next renders return, where a test needs them to change or to wait; null = [renderResult]. */
    var nextRender: (suspend (pageIndex: Int) -> PdfPageResult)? = null

    override suspend fun prefetchAdjacent(documentId: Long, visiblePageIndex: Int, targetWidthPx: Int) {
        prefetchCalls += PrefetchCall(documentId, visiblePageIndex, targetWidthPx)
    }

    override suspend fun closeDocument(documentId: Long) {
        closeCalls += documentId
    }

    override suspend fun closeViewerSession(documentId: Long) {
        closeViewerSessionCalls += documentId
        closeDocument(documentId)
    }

    override suspend fun purgeSensitiveArtifacts() {
        purgeCalls += 1
    }
}

private data class RenderCall(
    val documentId: Long,
    val pageIndex: Int,
    val priority: PdfPageRenderPriority
)

private data class PrefetchCall(
    val documentId: Long,
    val visiblePageIndex: Int,
    val targetWidthPx: Int
)
