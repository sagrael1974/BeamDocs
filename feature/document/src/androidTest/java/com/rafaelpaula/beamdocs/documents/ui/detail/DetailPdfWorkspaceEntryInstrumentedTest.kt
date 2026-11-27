package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.rafaelpaula.beamdocs.core.file.PdfPageOpenResult
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderPriority
import com.rafaelpaula.beamdocs.core.file.PdfPageResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentEditingBaseAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerDocument
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerDocumentResolver
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerVersion
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerPageLoader
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The PDF workspace opens once per Detail entry: only for a loaded document,
 * only once the shell has drawn and the route is in the foreground, and never
 * again on resume or when the route is composed again on the same entry, which
 * the viewer restores by itself. The view model owns "once"; it lives as long as
 * the entry, this composition does not.
 */
class DetailPdfWorkspaceEntryInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var document by mutableStateOf<DocumentDetailUiModel?>(null)
    private var canAttach by mutableStateOf(false)
    private var isComposed by mutableStateOf(true)
    private val openedPages = mutableListOf<Int>()

    @Test
    fun aDocumentLoadedBeforeTheFirstDrawWaitsForIt() {
        setEntry()
        composeRule.runOnIdle { document = document() }
        composeRule.runOnIdle { assertEquals("opens before attach", emptyList<Int>(), openedPages) }

        composeRule.runOnIdle { canAttach = true }

        composeRule.runOnIdle { assertEquals(listOf(0), openedPages) }
    }

    @Test
    fun aDocumentLoadedAfterTheFirstDrawOpensOnce() {
        setEntry()

        composeRule.runOnIdle {
            document = document()
            canAttach = true
        }

        composeRule.runOnIdle { assertEquals(listOf(0), openedPages) }
    }

    @Test
    fun aBackgroundedRouteDoesNotOpen() {
        setEntry()

        composeRule.runOnIdle {
            document = document()
            canAttach = false
        }

        composeRule.runOnIdle { assertEquals(emptyList<Int>(), openedPages) }
    }

    @Test
    fun resumeDoesNotOpenAgain() {
        val loader = FakePageLoader()
        val viewModel = viewModel(loader)
        setEntry(viewModel)
        composeRule.runOnIdle {
            document = document(pageCount = PAGE_COUNT)
            canAttach = true
        }
        composeRule.waitUntil { viewModel.uiState.value.pageCount == PAGE_COUNT }
        composeRule.runOnIdle { viewModel.onVisiblePageChanged(pageIndex = 2, targetWidthPx = WIDTH_PX) }

        composeRule.runOnIdle { canAttach = false }
        composeRule.runOnIdle { canAttach = true }
        composeRule.runOnIdle { document = document(pageCount = PAGE_COUNT).copy(displayName = "Synthetic renamed") }

        composeRule.runOnIdle {
            assertEquals(2, viewModel.uiState.value.visiblePage)
            assertEquals(1, loader.openCalls.size)
        }
    }

    @Test
    fun aRouteComposedAgainOnTheSameEntryKeepsTheRestoredPage() {
        // App Lock removes the nav host: the route's remembered state is gone, its
        // view model is not. The lifecycle observer restores before the shell draws.
        val loader = FakePageLoader()
        val viewModel = viewModel(loader)
        setEntry(viewModel)
        composeRule.runOnIdle {
            document = document(pageCount = PAGE_COUNT)
            canAttach = true
        }
        composeRule.waitUntil { viewModel.uiState.value.pageCount == PAGE_COUNT }
        composeRule.runOnIdle {
            viewModel.onVisiblePageChanged(pageIndex = 2, targetWidthPx = WIDTH_PX)
            viewModel.onBackgroundedOrLocked()
            isComposed = false
        }
        composeRule.runOnIdle { viewModel.restoreAfterBackgroundIfNeeded() }
        composeRule.waitUntil { loader.openCalls.size == 2 && viewModel.uiState.value.pageCount == PAGE_COUNT }

        composeRule.runOnIdle { isComposed = true }

        composeRule.runOnIdle {
            assertEquals(2, viewModel.uiState.value.visiblePage)
            assertEquals(2, loader.openCalls.size)
        }
    }

    @Test
    fun aNewEntryAfterBackOpensAgain() {
        val firstLoader = FakePageLoader()
        val firstEntry = viewModel(firstLoader)
        var entry by mutableStateOf(firstEntry)
        setViewModelEntry { entry }
        composeRule.runOnIdle {
            document = document(pageCount = PAGE_COUNT)
            canAttach = true
        }
        composeRule.waitUntil { firstEntry.uiState.value.pageCount == PAGE_COUNT }
        composeRule.runOnIdle {
            firstEntry.onVisiblePageChanged(pageIndex = 2, targetWidthPx = WIDTH_PX)
            isComposed = false
        }

        val secondLoader = FakePageLoader()
        val secondEntry = viewModel(secondLoader)
        composeRule.runOnIdle {
            entry = secondEntry
            isComposed = true
        }

        composeRule.waitUntil { secondEntry.uiState.value.pageCount == PAGE_COUNT }
        composeRule.runOnIdle {
            assertEquals(0, secondEntry.uiState.value.visiblePage)
            assertEquals(1, secondLoader.openCalls.size)
        }
    }

    @Test
    fun aDocumentOpenedToBeSignedStartsOnItsLastPage() {
        val loader = FakePageLoader()
        val viewModel = viewModel(loader)
        setEntry(viewModel, opensOnLastPage = true)

        composeRule.runOnIdle {
            document = document(pageCount = PAGE_COUNT)
            canAttach = true
        }

        composeRule.waitUntil { viewModel.uiState.value.pageCount == PAGE_COUNT }
        composeRule.runOnIdle {
            assertEquals(PAGE_COUNT - 1, viewModel.uiState.value.visiblePage)
            assertEquals(1, loader.openCalls.size)
        }
    }

    @Test
    fun aDocumentWithoutAFileDoesNotOpen() {
        setEntry()

        composeRule.runOnIdle {
            document = document().copy(pdfPath = null)
            canAttach = true
        }

        composeRule.runOnIdle { assertEquals(emptyList<Int>(), openedPages) }
    }

    private fun setEntry() {
        composeRule.setContent {
            DocumentDetailPdfWorkspaceEntry(
                document = document,
                canAttach = canAttach,
                opensOnLastPage = false,
                onOpen = { _, _, initialPage, _ -> openedPages += initialPage }
            )
        }
        composeRule.waitForIdle()
    }

    private fun setEntry(viewModel: PdfViewerViewModel, opensOnLastPage: Boolean = false) =
        setViewModelEntry(opensOnLastPage) { viewModel }

    /** The production hand-off, composed only while [isComposed]. */
    private fun setViewModelEntry(opensOnLastPage: Boolean = false, viewModel: () -> PdfViewerViewModel) {
        composeRule.setContent {
            if (isComposed) {
                val entryViewModel = viewModel()
                DocumentDetailPdfWorkspaceEntry(
                    document = document,
                    canAttach = canAttach,
                    opensOnLastPage = opensOnLastPage,
                    onOpen = entryViewModel::openDetailDocument
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun viewModel(loader: FakePageLoader) = PdfViewerViewModel(loader, SyntheticDocumentResolver, NoEditingBase)

    private fun document(pageCount: Int = 1) = DocumentDetailUiModel(
        id = 1L,
        fileName = "Synthetic.pdf",
        displayName = "Synthetic",
        formattedDate = "14 Sep 2026, 12:00",
        pageCount = pageCount,
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        pdfPath = "synthetic.pdf"
    )
}

private const val PAGE_COUNT = 5
private const val WIDTH_PX = 900

/** Restore re-reads the row through the resolver; the synthetic row matches [document]. */
private object SyntheticDocumentResolver : PdfViewerDocumentResolver {
    override suspend fun getDocument(documentId: Long, version: PdfViewerVersion) = PdfViewerDocument(
        id = documentId,
        fileName = "Synthetic.pdf",
        displayName = "Synthetic",
        pdfPath = "synthetic.pdf",
        thumbnailUri = null,
        pageCount = PAGE_COUNT
    )
}

/** These tests never edit: the editing base is never asked for, only released. */
private object NoEditingBase : DocumentEditingBaseAccess {
    override suspend fun pdfPath(documentId: Long): String? = throw UnsupportedOperationException()
    override suspend fun <T> withPdf(documentId: Long, block: suspend (File) -> T): DocumentPdfReadResult<T> =
        throw UnsupportedOperationException()
    override suspend fun committedLayout(documentId: Long): PageLayout? = throw UnsupportedOperationException()
    override fun release(documentId: Long) = Unit
}

private class FakePageLoader : PdfViewerPageLoader {
    val openCalls = CopyOnWriteArrayList<Long>()

    override suspend fun openDocument(documentId: Long, pdfPath: String): PdfPageOpenResult {
        openCalls += documentId
        return PdfPageOpenResult.Success(pageCount = PAGE_COUNT, reusedSession = false)
    }

    override suspend fun renderPage(
        documentId: Long,
        pageIndex: Int,
        targetWidthPx: Int,
        priority: PdfPageRenderPriority
    ): PdfPageResult = PdfPageResult.Error(pageIndex, PdfViewerPageRenderError.RENDER_FAILED)

    override suspend fun prefetchAdjacent(documentId: Long, visiblePageIndex: Int, targetWidthPx: Int) = Unit

    override suspend fun closeDocument(documentId: Long) = Unit
}
