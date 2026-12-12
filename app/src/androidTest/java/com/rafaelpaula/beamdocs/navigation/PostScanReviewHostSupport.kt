package com.rafaelpaula.beamdocs.navigation

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerSession
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionGateway
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionOpenResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailController
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionUiState
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanPreviewSessionOwner
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanPreviewViewModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewLifecycle
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewNavigation
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewRoute
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/*
 * A synthetic finished review for the hosted PostScan tests of `postscan-b-screen` (P2-AC5,
 * P2-AC6, P2-AC8, P2-AC9): the public `PostScanReviewRoute` inside `PostScanTheme`, as both
 * destinations of `PostScanDestinations.kt` host it, fed by a recording controller and a preview
 * view model whose PDF session renders blank synthetic pages. No file, no database, no real name.
 */

/** The synthetic name of the scope's side-by-side (section 9, F19). */
internal const val SyntheticReviewName = "Umowa najmu mieszkania – 16.11.2026"

/** Synthetic folders: "Dom" is the side-by-side folder. */
internal val SyntheticFolders = listOf(FolderItem(3L, "Dom", 0L), FolderItem(4L, "Rachunki", 0L))

/** Width / height of a synthetic page: A4. */
private const val PAGE_WIDTH = 1240
private const val PAGE_HEIGHT = 1754

/**
 * The tags of `PostScanReviewTestTags` (internal to `:feature:postscan`), as the review and the
 * curtain set them. A renamed tag turns these tests red rather than silently matching nothing:
 * every lookup asserts its count.
 */
internal object PostScanTags {
    const val Header = "post_scan_header"
    const val Title = "post_scan_title"
    const val NameCard = "post_scan_name_card"
    const val NameField = "post_scan_name_field"
    const val Preview = "post_scan_preview"
    const val SmartCard = "post_scan_smart_card"
    const val ImportNote = "post_scan_import_note"
    const val FolderCard = "post_scan_folder_card"
    const val SaveBar = "post_scan_save_bar"
    const val SaveAction = "post_scan_save_action"
    const val DiscardAction = "post_scan_discard_action"
}

/** A pending, two-page scan with no Smart proposal and no import note: the matched fixture (F13). */
internal fun syntheticReviewDocument(
    name: String = SyntheticReviewName,
    sourceType: String = SOURCE_TYPE_SCAN
) = DocumentDetailUiModel(
    id = SyntheticDocumentId,
    fileName = "$name.pdf",
    displayName = name,
    pageCount = 2,
    formattedDate = "",
    thumbnailUri = null,
    fileUri = "",
    pdfPath = "synthetic-review.pdf",
    ocrStatus = OcrStatus.DONE,
    extractedText = null,
    sourceType = sourceType,
    isPending = true
)

internal const val SyntheticDocumentId = 7L

/** The curtain's still of page one, in the same A4 shape the synthetic session renders. */
internal fun syntheticHandoffPreview(name: String = SyntheticReviewName) = PostScanHandoffPreview(
    bitmap = blankPage(PAGE_WIDTH / 4),
    pageIndex = 0,
    pageCount = 2,
    documentName = name
)

private fun blankPage(width: Int): Bitmap =
    Bitmap.createBitmap(width, width * PAGE_HEIGHT / PAGE_WIDTH, Bitmap.Config.ARGB_8888)
        .apply { eraseColor(android.graphics.Color.WHITE) }

/** Records every action; events are emitted by the test. */
internal class RecordingReviewController(document: DocumentDetailUiModel) : DocumentDetailController {
    override val uiState = MutableStateFlow<DocumentDetailUiState>(DocumentDetailUiState.Success(document))
    override val preSaveHeaderRecognition = MutableStateFlow(PreSaveHeaderRecognitionUiState.Idle)
    val emitted = MutableSharedFlow<DocumentDetailEvent>(extraBufferCapacity = 8)
    override val events = emitted
    override val isPro = MutableStateFlow(false)
    override val folders = MutableStateFlow(SyntheticFolders)
    val actions = mutableListOf<DocumentDetailAction>()

    override fun loadDocument(id: Long) = Unit
    override fun onAction(action: DocumentDetailAction) {
        actions += action
    }
    override fun onShareCompleted() = unsupported()
    override fun onShareFailed(errorType: String) = unsupported()
    override fun onOpenFailed(errorType: String) = unsupported()
    override fun onPrintFailed(errorType: String) = unsupported()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("not used by the review")
}

/** Counts of the host callbacks the review reached. */
internal class ReviewHostCounts {
    var navigateBack = 0
    var navigateToDocuments = 0
    var exitStarted = 0
    var exitCancelled = 0
    var ready = 0
}

/** A preview view model whose session renders blank synthetic A4 pages. */
internal fun syntheticPreviewViewModel(): PostScanPreviewViewModel = PostScanPreviewViewModel(
    PostScanPreviewSessionOwner(
        gateway = SyntheticPdfGateway,
        dispatchers = CoroutineDispatchers(main = Dispatchers.Main, io = Dispatchers.IO, default = Dispatchers.Default)
    )
)

private object SyntheticPdfGateway : PdfViewerSessionGateway {
    override suspend fun openSession(pdfPath: String, purpose: ReadablePdfPurpose): PdfViewerSessionOpenResult =
        PdfViewerSessionOpenResult.Success(
            object : PdfViewerSession {
                override val pageCount = 2
                override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult =
                    PdfViewerPageRenderResult.Ready(blankPage(targetWidthPx))
                override fun close() = Unit
            }
        )
}

/** The finished review as the session destination hosts it: `PostScanReviewRoute` in `PostScanTheme`. */
@Composable
internal fun HostedPostScanReview(
    controller: RecordingReviewController,
    previewViewModel: PostScanPreviewViewModel,
    counts: ReviewHostCounts
) {
    PostScanTheme {
        PostScanReviewRoute(
            documentId = SyntheticDocumentId,
            navigation = PostScanReviewNavigation(
                onNavigateBack = { counts.navigateBack++ },
                onNavigateToDocuments = { counts.navigateToDocuments++ },
                onNavigateToPaywall = {}
            ),
            controller = controller,
            lifecycle = PostScanReviewLifecycle(
                onReady = { counts.ready++ },
                onExitStarted = { counts.exitStarted++ },
                onExitCancelled = { counts.exitCancelled++ }
            ),
            previewViewModel = previewViewModel
        )
    }
}
