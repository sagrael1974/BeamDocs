package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.rafaelpaula.beamdocs.core.file.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel

/**
 * Asks to open the PDF workspace whenever a loaded document can attach.
 *
 * Only the first ask per Detail entry opens: [PdfViewerViewModel.openDetailEntryDocument]
 * owns that rule, because this composition does not live as long as the entry. App Lock
 * removes the nav host and rotation recreates it, and a flag remembered here would come
 * back cleared and re-open on page 0, racing `restoreAfterBackgroundIfNeeded` (the resume
 * owner, which restores the saved page). The same holds for the ask on every resume, when
 * `canAttach` flips false→true.
 *
 * [opensOnLastPage] starts the viewer on the last page instead of the first, so a
 * document opened to be signed never visibly scrolls there. The caller reads it once
 * on entry: the screen consumes the signing request as soon as it arms signing, which
 * can happen before the viewer is allowed to attach.
 */
@Composable
internal fun DocumentDetailPdfWorkspaceEntry(
    document: DocumentDetailUiModel?,
    canAttach: Boolean,
    opensOnLastPage: Boolean,
    onOpen: (
        document: DocumentDetailUiModel,
        pdfPath: String,
        initialPage: Int,
        targetWidthPx: Int
    ) -> Unit
) {
    val context = LocalContext.current
    // Predict the width PdfWorkspaceContent will measure so the first render and
    // the measurement-driven render target the same value and the second
    // deduplicates (F4). The measured width stays authoritative (§6.2/§6.4).
    val predictedPreviewWidthPx = remember {
        val metrics = context.resources.displayMetrics
        PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
            density = metrics.density
        )
    }
    LaunchedEffect(document?.id, canAttach) {
        // pdfPath is the artifact path the data layer resolved, not the stored column value
        // (slice 4C-3). A Success state always carries one — isFileAvailable is false without
        // it, which routes to FileNotFound — so a null here means there is nothing to open.
        val previewPdfPath = document?.pdfPath
        if (document != null && previewPdfPath != null && canAttach) {
            // Detail already resolved the row (loadDocumentForPreview), so hand the
            // resolved fields straight to the viewer instead of re-reading the row
            // through documentResolver (F3, plan §5).
            onOpen(
                document,
                previewPdfPath,
                detailEntryPage(opensOnLastPage, document.pageCount),
                predictedPreviewWidthPx
            )
        }
    }
}

/**
 * Hands the row Detail already resolved straight to the viewer. Detail reads that row without a
 * readable thumbnail, so the session takes the one the entry arrived with: page 0 loading again
 * later, after the background, then shows it instead of an empty page and a spinner.
 */
internal fun PdfViewerViewModel.openDetailDocument(
    document: DocumentDetailUiModel,
    pdfPath: String,
    initialPage: Int,
    targetWidthPx: Int,
    entryThumbnailUri: String? = null
) = openDetailEntryDocument(
    documentId = document.id,
    pdfPath = pdfPath,
    displayName = document.displayName,
    fileName = document.fileName,
    thumbnailUri = document.thumbnailUri ?: entryThumbnailUri,
    pageCount = document.pageCount,
    initialPage = initialPage,
    targetWidthPx = targetWidthPx
)

/** The page the viewer opens on: the first, or the last for a document opened to be signed. */
internal fun detailEntryPage(opensOnLastPage: Boolean, pageCount: Int): Int =
    if (opensOnLastPage) (pageCount - 1).coerceAtLeast(0) else 0

/**
 * A card thumbnail pictures page zero, and signing opens on the last page, so it may
 * stand in for the page only when the two are the same page. An unknown count is not
 * one page: picturing the wrong page would flash before the render replaces it.
 */
internal fun signingEntryThumbnailUri(thumbnailUri: String?, pageCount: Int): String? =
    thumbnailUri.takeIf { pageCount == 1 }
